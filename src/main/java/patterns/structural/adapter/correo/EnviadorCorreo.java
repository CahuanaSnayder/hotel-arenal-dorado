package patterns.structural.adapter.correo;

/**
 * PATRÓN ESTRUCTURAL: ADAPTER (interfaz objetivo).
 *
 * Lo único que el sistema necesita para enviar un correo. Los servicios (restablecer la
 * contraseña, avisos al huésped) dependen de esta interfaz y no del proveedor real.
 */
public interface EnviadorCorreo {

    void enviar(String para, String nombre, String asunto, String texto);

    /** true si los correos llegan de verdad (false en modo consola). */
    boolean esReal();
}
