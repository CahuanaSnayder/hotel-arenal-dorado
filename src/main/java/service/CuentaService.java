package service;

import model.Usuario;
import repository.UsuarioRepository;
import security.CodigoQr;
import security.PoliticaContrasena;
import security.PoliticaDosPasos;
import security.Totp;
import util.PasswordUtil;

/**
 * Lo que cada miembro del personal puede hacer con su propia cuenta:
 * cambiar su contraseña y activar o desactivar la verificación en dos pasos.
 */
public class CuentaService {

    public static final String EMISOR = "Hotel Arenal Dorado";

    /** Datos para configurar la app autenticadora: la clave y el mismo dato como código QR. */
    public record ConfiguracionTotp(String secreto, String uri, String qr) { }

    private final UsuarioRepository repository;
    private final Totp totp;
    private final boolean dosPasosObligatorio;

    public CuentaService(UsuarioRepository repository) {
        this(repository, new Totp());
    }

    public CuentaService(UsuarioRepository repository, Totp totp) {
        this(repository, totp, PoliticaDosPasos.obligatoriaPorEntorno());
    }

    public CuentaService(UsuarioRepository repository, Totp totp, boolean dosPasosObligatorio) {
        this.repository = repository;
        this.totp = totp;
        this.dosPasosObligatorio = dosPasosObligatorio;
    }

    public boolean isDosPasosObligatorio() {
        return dosPasosObligatorio;
    }

    public Usuario obtener(int idUsuario) {
        Usuario u = repository.buscarPorId(idUsuario);
        if (u == null) {
            throw new IllegalArgumentException("La cuenta ya no existe.");
        }
        return u;
    }

    public void cambiarContrasena(int idUsuario, String actual, String nueva) {
        Usuario u = obtener(idUsuario);
        if (!PasswordUtil.verificar(actual, u.getContrasena())) {
            throw new IllegalArgumentException("La contraseña actual no es correcta.");
        }
        PoliticaContrasena.validar(nueva, u.getUsuario());
        if (PasswordUtil.verificar(nueva, u.getContrasena())) {
            throw new IllegalArgumentException("La contraseña nueva debe ser distinta de la actual.");
        }
        repository.actualizarContrasena(idUsuario, PasswordUtil.hash(nueva));
    }

    /** Primer paso: genera una clave nueva. No se guarda hasta que el usuario confirme un código. */
    public ConfiguracionTotp prepararTotp(int idUsuario) {
        Usuario u = obtener(idUsuario);
        String secreto = Totp.generarSecreto();
        String uri = Totp.uriConfiguracion(EMISOR, u.getUsuario(), secreto);
        return new ConfiguracionTotp(secreto, uri, CodigoQr.comoDataUri(uri));
    }

    /** Segundo paso: si el código de la app coincide, la verificación en dos pasos queda activa. */
    public void activarTotp(int idUsuario, String secreto, String codigo) {
        obtener(idUsuario);
        if (secreto == null || totp.verificar(secreto, codigo, -1) < 0) {
            throw new IllegalArgumentException("El código no coincide. Revise la hora del celular e intente de nuevo.");
        }
        repository.actualizarTotp(idUsuario, secreto, true);
    }

    /** Desactivar exige la contraseña actual, para que una sesión olvidada abierta no baste. */
    public void desactivarTotp(int idUsuario, String contrasena) {
        if (dosPasosObligatorio) {
            throw new IllegalArgumentException("La verificación en dos pasos es obligatoria para el personal. "
                    + "Si cambió de celular, pida al administrador que la reinicie.");
        }
        Usuario u = obtener(idUsuario);
        if (!PasswordUtil.verificar(contrasena, u.getContrasena())) {
            throw new IllegalArgumentException("La contraseña no es correcta.");
        }
        repository.actualizarTotp(idUsuario, null, false);
    }
}
