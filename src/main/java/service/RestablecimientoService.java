package service;

import model.Usuario;
import patterns.structural.adapter.correo.EnviadorCorreo;
import repository.TokenRepository;
import repository.UsuarioRepository;
import security.PoliticaContrasena;
import util.PasswordUtil;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;

/**
 * "Olvidé mi contraseña" del personal.
 *
 * Seguridad:
 * - El token es aleatorio (256 bits), dura 30 minutos y sirve una sola vez.
 * - En la base solo se guarda su hash SHA-256: quien lea la base no puede usar los enlaces.
 * - La respuesta es siempre la misma, exista o no la cuenta (no revela qué usuarios existen).
 * - El enlace lleva el token después de "#", así no queda en los registros del servidor.
 */
public class RestablecimientoService {

    public static final Duration VIGENCIA = Duration.ofMinutes(30);
    public static final String RESPUESTA = "Si la cuenta tiene un correo registrado, enviamos un enlace "
            + "para restablecer la contraseña. Revise su bandeja de entrada (y la de spam).";

    private static final SecureRandom RANDOM = new SecureRandom();

    private final UsuarioRepository usuarios;
    private final TokenRepository tokens;
    private final EnviadorCorreo correo;
    /** Dirección completa del panel del personal (puede ser una ruta secreta). */
    private final String urlPanel;
    private final Clock reloj;

    public RestablecimientoService(UsuarioRepository usuarios, TokenRepository tokens, EnviadorCorreo correo,
                                   String urlPanel, Clock reloj) {
        this.usuarios = usuarios;
        this.tokens = tokens;
        this.correo = correo;
        this.urlPanel = urlPanel.endsWith("/") ? urlPanel.substring(0, urlPanel.length() - 1) : urlPanel;
        this.reloj = reloj;
    }

    /** Envía el enlace si encuentra la cuenta (por usuario o correo). Devuelve siempre el mismo mensaje. */
    public String solicitar(String usuarioOCorreo) {
        if (usuarioOCorreo == null || usuarioOCorreo.isBlank() || usuarioOCorreo.length() > 120) {
            throw new IllegalArgumentException("Ingrese su usuario o correo.");
        }
        String dato = usuarioOCorreo.trim();
        Usuario u = dato.contains("@") ? usuarios.buscarPorEmail(dato) : usuarios.buscarPorUsuario(dato);
        if (u != null && u.getEmail() != null && !u.getEmail().isBlank()) {
            String token = generarToken();
            tokens.guardar(u.getIdUsuario(), hash(token), LocalDateTime.now(reloj).plus(VIGENCIA));
            correo.enviar(u.getEmail(), u.getUsuario(), "Restablecer contraseña · Hotel Arenal Dorado",
                    "Hola " + u.getUsuario() + ". Para elegir una nueva contraseña abra este enlace "
                            + "(vence en " + VIGENCIA.toMinutes() + " minutos y sirve una sola vez): "
                            + urlPanel + "/#restablecer=" + token
                            + "  Si usted no lo pidió, ignore este correo: su contraseña no cambia.");
        }
        return RESPUESTA;
    }

    /** Canjea el token y guarda la nueva contraseña. */
    public void restablecer(String token, String nueva) {
        if (token == null || !token.matches("[A-Za-z0-9_-]{20,100}")) {
            throw new IllegalArgumentException("El enlace no es válido o ya venció. Solicite uno nuevo.");
        }
        PoliticaContrasena.validar(nueva, null); // antes de gastar el token
        Integer idUsuario = tokens.canjear(hash(token), LocalDateTime.now(reloj));
        Usuario u = idUsuario == null ? null : usuarios.buscarPorId(idUsuario);
        if (u == null) {
            throw new IllegalArgumentException("El enlace no es válido o ya venció. Solicite uno nuevo.");
        }
        PoliticaContrasena.validar(nueva, u.getUsuario());
        usuarios.actualizarContrasena(u.getIdUsuario(), PasswordUtil.hash(nueva));
    }

    private static String generarToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String hash(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
