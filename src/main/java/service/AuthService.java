package service;

import model.Usuario;
import repository.UsuarioRepository;
import security.LimitadorIntentos;
import util.PasswordUtil;

import java.time.Duration;
import java.util.Locale;

/**
 * SRP: solo contiene la lógica de autenticación.
 *
 * Seguridad:
 * - Bloqueo temporal tras varios intentos fallidos (contra fuerza bruta).
 * - Mismo tiempo de respuesta exista o no el usuario (no revela qué usuarios existen).
 * - Mensaje de error genérico: no dice si falló el usuario o la contraseña.
 * - Migra a hash PBKDF2 cualquier contraseña antigua en texto plano.
 */
public class AuthService {

    public static final int MAX_INTENTOS = 5;
    private static final Duration VENTANA_BLOQUEO = Duration.ofMinutes(5);
    private static final int LONGITUD_MAXIMA = 100;

    /** Hash de referencia para gastar el mismo tiempo cuando el usuario no existe. */
    private static final String HASH_FICTICIO = PasswordUtil.hash("contrasena-ficticia-para-igualar-tiempos");

    private final UsuarioRepository repository;
    private final LimitadorIntentos intentosFallidos;

    public AuthService(UsuarioRepository repository) {
        this(repository, new LimitadorIntentos(MAX_INTENTOS, VENTANA_BLOQUEO));
    }

    public AuthService(UsuarioRepository repository, LimitadorIntentos intentosFallidos) {
        this.repository = repository;
        this.intentosFallidos = intentosFallidos;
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
        return encontrado;
    }
}
