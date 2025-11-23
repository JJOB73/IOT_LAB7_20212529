package com.example.registro.dto;

/**
 * DTO para la respuesta del registro
 */
public class RegistroResponse {
    
    private boolean exitoso;
    private String mensaje;

    // Constructor vacío requerido por Jackson
    public RegistroResponse() {
    }

    // Constructor con parámetros
    public RegistroResponse(boolean exitoso, String mensaje) {
        this.exitoso = exitoso;
        this.mensaje = mensaje;
    }

    // Getters y Setters
    public boolean isExitoso() {
        return exitoso;
    }

    public void setExitoso(boolean exitoso) {
        this.exitoso = exitoso;
    }

    public String getMensaje() {
        return mensaje;
    }

    public void setMensaje(String mensaje) {
        this.mensaje = mensaje;
    }
}

