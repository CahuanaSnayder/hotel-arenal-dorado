package security;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URLEncoder;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.time.Clock;
import java.util.Locale;

/**
 * Verificación en dos pasos con códigos de un solo uso basados en el tiempo (TOTP, RFC 6238),
 * compatible con Google Authenticator, Microsoft Authenticator, Authy, etc.
 *
 * - La clave secreta (160 bits, Base32) se comparte una sola vez mediante un código QR.
 * - Cada 30 segundos se genera un código de 6 dígitos con HMAC-SHA1(clave, intervalo).
 * - Se acepta el intervalo anterior y el siguiente para tolerar relojes desfasados.
 * - verificar() devuelve el intervalo usado para impedir que el mismo código se use dos veces.
 */
public final class Totp {

    public static final int DIGITOS = 6;
    public static final int PERIODO_SEGUNDOS = 30;
    private static final int TOLERANCIA = 1;
    private static final String BASE32 = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final Clock reloj;

    public Totp() {
        this(Clock.systemUTC());
    }

    public Totp(Clock reloj) {
        this.reloj = reloj;
    }

    /** Nueva clave aleatoria de 160 bits en Base32 (32 caracteres). */
    public static String generarSecreto() {
        byte[] bytes = new byte[20];
        RANDOM.nextBytes(bytes);
        return base32(bytes);
    }

    /** Dirección otpauth:// que se convierte en QR para la app autenticadora. */
    public static String uriConfiguracion(String emisor, String cuenta, String secreto) {
        String etiqueta = codificar(emisor) + ":" + codificar(cuenta);
        return "otpauth://totp/" + etiqueta + "?secret=" + secreto + "&issuer=" + codificar(emisor)
                + "&algorithm=SHA1&digits=" + DIGITOS + "&period=" + PERIODO_SEGUNDOS;
    }

    /**
     * Verifica el código.
     *
     * @param ultimoIntervaloUsado intervalo del último código aceptado (o -1); no se acepta uno igual o anterior.
     * @return el intervalo del código aceptado, o -1 si el código no es válido.
     */
    public long verificar(String secreto, String codigo, long ultimoIntervaloUsado) {
        if (secreto == null || codigo == null) {
            return -1;
        }
        String limpio = codigo.replace(" ", "").trim();
        if (!limpio.matches("\\d{" + DIGITOS + "}")) {
            return -1;
        }
        byte[] clave = decodificarBase32(secreto);
        long actual = intervaloActual();
        for (long i = actual - TOLERANCIA; i <= actual + TOLERANCIA; i++) {
            if (i > ultimoIntervaloUsado && iguales(generar(clave, i), limpio)) {
                return i;
            }
        }
        return -1;
    }

    /** Código vigente (lo usan las pruebas automáticas). */
    public String codigoActual(String secreto) {
        return generar(decodificarBase32(secreto), intervaloActual());
    }

    private long intervaloActual() {
        return reloj.instant().getEpochSecond() / PERIODO_SEGUNDOS;
    }

    private static String generar(byte[] clave, long intervalo) {
        try {
            Mac mac = Mac.getInstance("HmacSHA1");
            mac.init(new SecretKeySpec(clave, "HmacSHA1"));
            byte[] hash = mac.doFinal(ByteBuffer.allocate(8).putLong(intervalo).array());
            int desplazamiento = hash[hash.length - 1] & 0x0f;
            int binario = ((hash[desplazamiento] & 0x7f) << 24)
                    | ((hash[desplazamiento + 1] & 0xff) << 16)
                    | ((hash[desplazamiento + 2] & 0xff) << 8)
                    | (hash[desplazamiento + 3] & 0xff);
            return String.format("%0" + DIGITOS + "d", binario % 1_000_000);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("No se pudo calcular el código TOTP.", e);
        }
    }

    /** Comparación en tiempo constante. */
    private static boolean iguales(String a, String b) {
        return java.security.MessageDigest.isEqual(a.getBytes(StandardCharsets.US_ASCII),
                b.getBytes(StandardCharsets.US_ASCII));
    }

    private static String base32(byte[] datos) {
        StringBuilder sb = new StringBuilder();
        int buffer = 0;
        int bits = 0;
        for (byte b : datos) {
            buffer = (buffer << 8) | (b & 0xff);
            bits += 8;
            while (bits >= 5) {
                sb.append(BASE32.charAt((buffer >> (bits - 5)) & 31));
                bits -= 5;
            }
        }
        if (bits > 0) {
            sb.append(BASE32.charAt((buffer << (5 - bits)) & 31));
        }
        return sb.toString();
    }

    private static byte[] decodificarBase32(String texto) {
        String limpio = texto.replace("=", "").replace(" ", "").toUpperCase(Locale.ROOT);
        ByteBuffer salida = ByteBuffer.allocate(limpio.length() * 5 / 8);
        int buffer = 0;
        int bits = 0;
        for (char c : limpio.toCharArray()) {
            int valor = BASE32.indexOf(c);
            if (valor < 0) {
                throw new IllegalArgumentException("Clave TOTP inválida.");
            }
            buffer = (buffer << 5) | valor;
            bits += 5;
            if (bits >= 8) {
                salida.put((byte) (buffer >> (bits - 8)));
                bits -= 8;
            }
        }
        return salida.array();
    }

    private static String codificar(String texto) {
        return URLEncoder.encode(texto, StandardCharsets.UTF_8).replace("+", "%20");
    }
}
