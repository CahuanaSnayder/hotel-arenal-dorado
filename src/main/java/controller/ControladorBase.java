package controller;

import security.Permisos;
import security.Permisos.Modulo;

import java.util.function.Supplier;

/**
 * Manejo uniforme de errores y permisos para los controladores de la interfaz Swing:
 * traduce las excepciones de negocio en mensajes y bloquea las operaciones que el rol
 * del usuario no puede realizar (misma matriz de permisos que la API web).
 */
abstract class ControladorBase {

    private static final String ERROR_GENERICO = "Ocurrió un error inesperado al procesar la operación.";

    private final ContextoSesion contexto;

    protected ControladorBase(ContextoSesion contexto) {
        this.contexto = contexto;
    }

    /** Operación que modifica datos: primero verifica que el rol pueda modificar el módulo. */
    protected boolean modificar(Modulo modulo, Operacion operacion, String mensajeExito) {
        if (!contexto.puedeModificar(modulo)) {
            contexto.setMensaje(Permisos.mensajeDenegado(contexto.getRol()));
            return false;
        }
        return ejecutar(operacion, mensajeExito);
    }

    protected boolean ejecutar(Operacion operacion, String mensajeExito) {
        try {
            boolean resultado = operacion.ejecutar();
            if (mensajeExito != null) {
                contexto.setMensaje(resultado ? mensajeExito : "La operación no pudo completarse.");
            }
            return resultado;
        } catch (RuntimeException e) {
            contexto.setMensaje(mensajeSeguro(e));
            return false;
        }
    }

    protected <T> T consultar(Supplier<T> consulta, T valorAlternativo) {
        try {
            T resultado = consulta.get();
            contexto.setMensaje("");
            return resultado;
        } catch (RuntimeException e) {
            contexto.setMensaje(mensajeSeguro(e));
            return valorAlternativo;
        }
    }

    protected void informar(String mensaje) {
        contexto.setMensaje(mensaje);
    }

    protected String ultimoMensaje() {
        return contexto.getMensaje();
    }

    protected ContextoSesion contexto() {
        return contexto;
    }

    private String mensajeSeguro(RuntimeException e) {
        String mensaje = e.getMessage();
        return mensaje == null || mensaje.isBlank() ? ERROR_GENERICO : mensaje;
    }

    @FunctionalInterface
    protected interface Operacion {
        boolean ejecutar();
    }
}
