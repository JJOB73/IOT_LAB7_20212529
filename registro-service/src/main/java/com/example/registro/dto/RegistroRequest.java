package com.example.registro.dto;

/**
 * DTO para recibir la petición de registro desde la app Android
 */
public class RegistroRequest {
    
    private String dni;
    private String email;

    // Constructor vacío requerido por Jackson
    public RegistroRequest() {
    }

    // Constructor con parámetros
    public RegistroRequest(String dni, String email) {
        this.dni = dni;
        this.email = email;
    }

    // Getters y Setters
    public String getDni() {
        return dni;
    }

    public void setDni(String dni) {
        this.dni = dni;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }
}

