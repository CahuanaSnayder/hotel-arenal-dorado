package api.seguridad;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.PublicKey;
import java.security.Signature;
import java.security.cert.CertificateFactory;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Verifica en el servidor el "ID token" que entrega Firebase Authentication al iniciar sesión
 * con Google (o con correo y contraseña de Firebase). Nunca se confía en lo que diga el navegador:
 *
 * 1. Firma RS256 válida con las claves públicas de Google (se descargan y se guardan en caché).
 * 2. aud = id del proyecto, iss = https://securetoken.google.com/<proyecto>.
 * 3. No vencido (exp), emitido en el pasado (iat) y con usuario (sub).
 * 4. Correo verificado (email_verified = true).
 *
 * La configuración pública de Firebase (apiKey, authDomain...) no es secreta: Firebase la diseñó
 * para estar en el navegador. Se lee de variables de entorno para no dejarla en el código.
 */
public class VerificadorFirebase {

    /** Datos públicos para inicializar Firebase en el navegador. */
    public record Configuracion(String apiKey, String authDomain, String projectId, String appId) { }

    /** Identidad ya verificada. */
    public record Identidad(String uid, String email, String nombre, String proveedor) { }

    private static final URI CERTIFICADOS = URI.create(
            "https://www.googleapis.com/robot/v1/metadata/x509/securetoken@system.gserviceaccount.com");
    private static final Pattern MAX_AGE = Pattern.compile("max-age=(\\d+)");
    private static final long TOLERANCIA_SEGUNDOS = 60;

    private final Configuracion configuracion;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private final ObjectMapper json = new ObjectMapper();
    private volatile Map<String, PublicKey> claves = Map.of();
    private volatile Instant clavesVencen = Instant.EPOCH;

    public VerificadorFirebase(Configuracion configuracion) {
        this.configuracion = configuracion;
    }

    public static VerificadorFirebase desdeEntorno() {
        String proyecto = System.getenv("FIREBASE_PROJECT_ID");
        String apiKey = System.getenv("FIREBASE_API_KEY");
        if (proyecto == null || proyecto.isBlank() || apiKey == null || apiKey.isBlank()) {
            return new VerificadorFirebase(null);
        }
        String dominio = System.getenv().getOrDefault("FIREBASE_AUTH_DOMAIN", proyecto.trim() + ".firebaseapp.com");
        return new VerificadorFirebase(new Configuracion(apiKey.trim(), dominio.trim(), proyecto.trim(),
                System.getenv().getOrDefault("FIREBASE_APP_ID", "").trim()));
    }

    public boolean habilitado() {
        return configuracion != null;
    }

    public Configuracion configuracion() {
        return configuracion;
    }

    public Identidad verificar(String idToken) {
        if (!habilitado()) {
            throw new IllegalStateException("El inicio de sesión con Google no está configurado.");
        }
        try {
            String[] partes = idToken == null ? new String[0] : idToken.split("\\.");
            if (partes.length != 3 || idToken.length() > 4096) {
                throw new IllegalArgumentException("token mal formado");
            }
            JsonNode cabecera = json.readTree(decodificar(partes[0]));
            JsonNode datos = json.readTree(decodificar(partes[1]));

            if (!"RS256".equals(cabecera.path("alg").asText())) {
                throw new IllegalArgumentException("algoritmo no permitido");
            }
            PublicKey clave = clave(cabecera.path("kid").asText());
            Signature firma = Signature.getInstance("SHA256withRSA");
            firma.initVerify(clave);
            firma.update((partes[0] + "." + partes[1]).getBytes(StandardCharsets.US_ASCII));
            if (!firma.verify(Base64.getUrlDecoder().decode(partes[2]))) {
                throw new IllegalArgumentException("firma inválida");
            }

            long ahora = Instant.now().getEpochSecond();
            String proyecto = configuracion.projectId();
            if (!proyecto.equals(datos.path("aud").asText())
                    || !("https://securetoken.google.com/" + proyecto).equals(datos.path("iss").asText())
                    || datos.path("exp").asLong() < ahora - TOLERANCIA_SEGUNDOS
                    || datos.path("iat").asLong() > ahora + TOLERANCIA_SEGUNDOS
                    || datos.path("sub").asText().isBlank()) {
                throw new IllegalArgumentException("token no válido para este proyecto o vencido");
            }
            String email = datos.path("email").asText("");
            if (email.isBlank() || !datos.path("email_verified").asBoolean(false)) {
                throw new SecurityException("Debe confirmar su correo antes de ingresar. "
                        + "Revise el enlace que le enviamos.");
            }
            return new Identidad(datos.path("sub").asText(), email.toLowerCase(),
                    datos.path("name").asText(""), datos.path("firebase").path("sign_in_provider").asText(""));
        } catch (SecurityException e) {
            throw new IllegalArgumentException(e.getMessage());
        } catch (Exception e) {
            throw new IllegalArgumentException("No se pudo verificar su inicio de sesión. Intente de nuevo.");
        }
    }

    private PublicKey clave(String kid) throws Exception {
        if (Instant.now().isAfter(clavesVencen) || !claves.containsKey(kid)) {
            descargarClaves();
        }
        PublicKey clave = claves.get(kid);
        if (clave == null) {
            throw new IllegalArgumentException("clave desconocida");
        }
        return clave;
    }

    private synchronized void descargarClaves() throws Exception {
        HttpResponse<String> r = http.send(HttpRequest.newBuilder(CERTIFICADOS).timeout(Duration.ofSeconds(10)).build(),
                HttpResponse.BodyHandlers.ofString());
        JsonNode certificados = json.readTree(r.body());
        CertificateFactory fabrica = CertificateFactory.getInstance("X.509");
        Map<String, PublicKey> nuevas = new HashMap<>();
        for (Iterator<Map.Entry<String, JsonNode>> it = certificados.fields(); it.hasNext(); ) {
            Map.Entry<String, JsonNode> e = it.next();
            nuevas.put(e.getKey(), fabrica.generateCertificate(new ByteArrayInputStream(
                    e.getValue().asText().getBytes(StandardCharsets.US_ASCII))).getPublicKey());
        }
        long segundos = 3600;
        Matcher m = MAX_AGE.matcher(r.headers().firstValue("Cache-Control").orElse(""));
        if (m.find()) {
            segundos = Long.parseLong(m.group(1));
        }
        claves = Map.copyOf(nuevas);
        clavesVencen = Instant.now().plusSeconds(segundos);
    }

    private static byte[] decodificar(String parte) {
        return Base64.getUrlDecoder().decode(parte);
    }
}
