package patterns.structural.adapter.correo;

/** Implementación de desarrollo: escribe el correo en la consola en lugar de enviarlo. */
public class CorreoConsola implements EnviadorCorreo {

    @Override
    public void enviar(String para, String nombre, String asunto, String texto) {
        System.out.println("[CORREO SIMULADO] Para: " + para + " | Asunto: " + asunto + " | " + texto);
    }

    @Override
    public boolean esReal() {
        return false;
    }
}
