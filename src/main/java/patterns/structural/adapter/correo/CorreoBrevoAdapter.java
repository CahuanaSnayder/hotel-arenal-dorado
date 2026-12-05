package patterns.structural.adapter.correo;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * PATRÓN ESTRUCTURAL: ADAPTER (adaptador).
 *
 * Traduce la llamada simple enviar(para, asunto, texto) a la API HTTP de Brevo
 * (POST /v3/smtp/email con JSON y la cabecera api-key). Se usa una API HTTPS y no SMTP
 * porque muchos servicios en la nube bloquean los puertos SMTP.
 *
 * El envío es asíncrono: la petición del usuario no espera al proveedor de correo.
 */
public class CorreoBrevoAdapter implements EnviadorCorreo {

    private static final URI API = URI.create("https://api.brevo.com/v3/smtp/email");

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private final ObjectMapper json = new ObjectMapper();
    private final String apiKey;
    private final String remitente;
    private final String nombreRemitente;

    public CorreoBrevoAdapter(String apiKey, String remitente, String nombreRemitente) {
        this.apiKey = apiKey;
        this.remitente = remitente;
        this.nombreRemitente = nombreRemitente;
    }

    @Override
    public void enviar(String para, String nombre, String asunto, String texto) {
        try {
            String cuerpo = json.writeValueAsString(Map.of(
                    "sender", Map.of("email", remitente, "name", nombreRemitente),
                    "to", List.of(Map.of("email", para, "name", nombre == null || nombre.isBlank() ? para : nombre)),
                    "subject", asunto,
                    "textContent", texto));
            HttpRequest peticion = HttpRequest.newBuilder(API)
                    .timeout(Duration.ofSeconds(15))
                    .header("api-key", apiKey)
                    .header("Content-Type", "application/json")
                    .header("Accept", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(cuerpo))
                    .build();
            http.sendAsync(peticion, HttpResponse.BodyHandlers.ofString())
                    .thenAccept(r -> {
                        if (r.statusCode() >= 300) {
                            System.err.println("[CORREO] Brevo rechazó el envío (" + r.statusCode() + "): " + r.body());
                        }
                    })
                    .exceptionally(e -> {
                        System.err.println("[CORREO] No se pudo contactar a Brevo: " + e.getMessage());
                        return null;
                    });
        } catch (Exception e) {
            System.err.println("[CORREO] No se pudo preparar el correo: " + e.getMessage());
        }
    }

    @Override
    public boolean esReal() {
        return true;
    }

    /** Elige el adaptador según la configuración: Brevo si hay BREVO_API_KEY, si no la consola. */
    public static EnviadorCorreo desdeEntorno() {
        String clave = System.getenv("BREVO_API_KEY");
        String remitente = System.getenv("CORREO_REMITENTE");
        if (clave == null || clave.isBlank() || remitente == null || remitente.isBlank()) {
            return new CorreoConsola();
        }
        String nombre = System.getenv().getOrDefault("CORREO_NOMBRE", "Hotel Arenal Dorado");
        return new CorreoBrevoAdapter(clave.trim(), remitente.trim(), nombre);
    }
}
