package controller;

/** Último mensaje para el usuario; lo comparten todos los controladores de la sesión. */
public class MensajeOperacion {

    private String texto = "";

    public String getTexto() {
        return texto;
    }

    void setTexto(String texto) {
        this.texto = texto;
    }
}
