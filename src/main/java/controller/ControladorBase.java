package controller;

import java.util.function.Supplier;

/**
 * Manejo uniforme de errores para los controladores de la interfaz Swing:
 * traduce las excepciones de negocio en mensajes para el usuario.
 */
abstract class ControladorBase {

    private final MensajeOperacion mensajes;

    protected ControladorBase(MensajeOperacion mensajes) {
        this.mensajes = mensajes;
    }

    protected boolean ejecutar(Operacion operacion, String mensajeExito) {
        try {
            boolean resultado = operacion.ejecutar();
            if (mensajeExito != null) {
                mensajes.setTexto(resultado ? mensajeExito : "La operación no pudo completarse.");
            }
            return resultado;
        } catch (RuntimeException e) {
            mensajes.setTexto(mensajeSeguro(e));
            return false;
        }
    }

    protected <T> T consultar(Supplier<T> consulta, T valorAlternativo) {
        try {
            T resultado = consulta.get();
            mensajes.setTexto("");
            return resultado;
        } catch (RuntimeException e) {
            mensajes.setTexto(mensajeSeguro(e));
            return valorAlternativo;
        }
    }

    protected void informar(String mensaje) {
        mensajes.setTexto(mensaje);
    }

    protected String ultimoMensaje() {
        return mensajes.getTexto();
    }

    private String mensajeSeguro(RuntimeException e) {
        String mensaje = e.getMessage();
        return mensaje == null || mensaje.isBlank()
                ? "Ocurrió un error inesperado al procesar la operación."
                : mensaje;
    }

    @FunctionalInterface
    protected interface Operacion {
        boolean ejecutar();
    }
}
