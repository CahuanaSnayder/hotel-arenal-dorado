package service;

import model.Usuario;
import repository.UsuarioRepository;
import security.LimitadorIntentos;
import security.PoliticaDosPasos;
import security.PoliticaContrasena;
import security.Totp;
import util.PasswordUtil;

import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * SRP: solo contiene la lógica de autenticación.
 *
 * Seguridad:
 * - Bloqueo temporal tras varios intentos fallidos (contra fuerza bruta).
 * - Mismo tiempo de respuesta exista o no el usuario (no revela qué usuarios existen).
 * - Mensaje de error genérico: no dice si falló el usuario o la contraseña.
 * - Migra a hash PBKDF2 cualquier contraseña antigua en texto plano.
 * - Verificación en dos pasos (TOTP): si la cuenta la tiene activa, la contraseña (o Google)
 *   no basta; además se pide el código de la app autenticadora, que no puede reutilizarse.
 * - Si la verificación en dos pasos es obligatoria (ver {@link PoliticaDosPasos}), quien aún no la
 *   tiene debe configurarla antes de usar el sistema.
 */
public class AuthService {

    public static final int MAX_INTENTOS = 5;
    private static final Duration VENTANA_BLOQUEO = Duration.ofMinutes(5);
    private static final int LONGITUD_MAXIMA = 100;

    /** Hash de referencia para gastar el mismo tiempo cuando el usuario no existe. */
    private static final String HASH_FICTICIO = PasswordUtil.hash("contrasena-ficticia-para-igualar-tiempos");

    private final UsuarioRepository repository;
    private final LimitadorIntentos intentosFallidos;
    private final LimitadorIntentos intentosCodigo = new LimitadorIntentos(MAX_INTENTOS, VENTANA_BLOQUEO);
    private final Totp totp;
    private final boolean dosPasosObligatorio;
    /** Último intervalo TOTP aceptado por usuario: el mismo código no sirve dos veces. */
    private final Map<Integer, Long> ultimoCodigo = new ConcurrentHashMap<>();

    public AuthService(UsuarioRepository repository) {
        this(repository, new LimitadorIntentos(MAX_INTENTOS, VENTANA_BLOQUEO), new Totp());
    }

    public AuthService(UsuarioRepository repository, LimitadorIntentos intentosFallidos) {
        this(repository, intentosFallidos, new Totp());
    }

    public AuthService(UsuarioRepository repository, LimitadorIntentos intentosFallidos, Totp totp) {
        this(repository, intentosFallidos, totp, PoliticaDosPasos.obligatoriaPorEntorno());
    }

    public AuthService(UsuarioRepository repository, LimitadorIntentos intentosFallidos, Totp totp,
                       boolean dosPasosObligatorio) {
        this.repository = repository;
        this.intentosFallidos = intentosFallidos;
        this.totp = totp;
        this.dosPasosObligatorio = dosPasosObligatorio;
    }

    public boolean isDosPasosObligatorio() {
        return dosPasosObligatorio;
    }

    /** true si la verificación en dos pasos es obligatoria y la cuenta todavía no la configuró. */
    public boolean debeConfigurarDosPasos(Usuario usuario) {
        return dosPasosObligatorio && usuario != null && !requiereSegundoFactor(usuario);
    }

    /**
     * Autentica al usuario.
     *
     * @param origen desde dónde se intenta (IP en la web, "escritorio" en Swing); el bloqueo
     *               se aplica a la combinación usuario + origen.
     * @return el usuario autenticado, con su rol.
     */
    public Usuario iniciarSesion(String usuario, String contrasena, String origen) {
        if (usuario == null || usuario.isBlank() || contrasena == null || contrasena.isEmpty()) {
            throw new IllegalArgumentException("Ingrese usuario y contraseña.");
        }
        if (usuario.length() > LONGITUD_MAXIMA || contrasena.length() > LONGITUD_MAXIMA) {
            throw new IllegalArgumentException("Usuario o contraseña incorrectos.");
        }
        String nombre = usuario.trim();
        String clave = nombre.toLowerCase(Locale.ROOT) + "|" + (origen == null ? "desconocido" : origen);
        if (intentosFallidos.estaBloqueado(clave)) {
            throw new SecurityException("Demasiados intentos fallidos. Espere "
                    + intentosFallidos.minutosDeBloqueo() + " minutos e intente de nuevo.");
        }

        Usuario encontrado = repository.buscarPorUsuario(nombre);
        if (encontrado == null) {
            PasswordUtil.verificar(contrasena, HASH_FICTICIO); // solo para igualar el tiempo de respuesta
        }
        boolean valida = encontrado != null && PasswordUtil.verificar(contrasena, encontrado.getContrasena());
        if (!valida) {
            intentosFallidos.registrar(clave);
            throw new IllegalArgumentException("Usuario o contraseña incorrectos.");
        }

        intentosFallidos.reiniciar(clave);
        if (!PasswordUtil.esHash(encontrado.getContrasena())) {
            repository.actualizarContrasena(encontrado.getIdUsuario(), PasswordUtil.hash(contrasena));
        }
        if (!encontrado.isDebeCambiarContrasena() && !PoliticaContrasena.cumple(contrasena, encontrado.getUsuario())) {
            // Contraseña débil (por ejemplo, la de fábrica): queda obligado a cambiarla antes de continuar.
            repository.marcarCambioObligatorio(encontrado.getIdUsuario());
            encontrado.setDebeCambiarContrasena(true);
        }
        return encontrado;
    }

    /** true si, además de la contraseña, hay que pedir el código de la app autenticadora. */
    public boolean requiereSegundoFactor(Usuario usuario) {
        return usuario != null && usuario.isTotpActivo() && usuario.getTotpSecreto() != null;
    }

    /**
     * Segundo paso del inicio de sesión: valida el código de 6 dígitos.
     * Tras 5 códigos incorrectos se bloquea igual que la contraseña.
     */
    public void verificarSegundoFactor(Usuario usuario, String codigo, String origen) {
        String clave = usuario.getIdUsuario() + "|" + (origen == null ? "desconocido" : origen);
        if (intentosCodigo.estaBloqueado(clave)) {
            throw new SecurityException("Demasiados códigos incorrectos. Espere "
                    + intentosCodigo.minutosDeBloqueo() + " minutos e intente de nuevo.");
        }
        Usuario actual = repository.buscarPorId(usuario.getIdUsuario());
        long ultimo = ultimoCodigo.getOrDefault(usuario.getIdUsuario(), -1L);
        long intervalo = actual == null ? -1 : totp.verificar(actual.getTotpSecreto(), codigo, ultimo);
        if (intervalo < 0) {
            intentosCodigo.registrar(clave);
            throw new IllegalArgumentException("Código incorrecto o vencido.");
        }
        intentosCodigo.reiniciar(clave);
        ultimoCodigo.put(usuario.getIdUsuario(), intervalo);
    }

    /**
     * Inicio de sesión con Google (Firebase): el token ya fue verificado y el correo está confirmado
     * por Google. Solo entra quien tenga ese correo registrado por el administrador.
     */
    public Usuario iniciarSesionConCorreo(String emailVerificado) {
        Usuario usuario = emailVerificado == null || emailVerificado.isBlank()
                ? null : repository.buscarPorEmail(emailVerificado.trim());
        if (usuario == null) {
            throw new IllegalArgumentException("Su cuenta de Google no está autorizada en el panel. "
                    + "Pida al administrador que registre su correo.");
        }
        return usuario;
    }
}
