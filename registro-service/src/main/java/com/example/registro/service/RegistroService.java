package com.example.registro.service;

import com.example.registro.client.ValidacionClient;
import com.example.registro.dto.RegistroRequest;
import com.example.registro.dto.RegistroResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import feign.FeignException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

@Service
public class RegistroService {

    @Autowired
    private ValidacionClient validacionClient;

    /**
     * Orquesta el proceso de registro:
     * 1. Valida el DNI usando el servicio de validación
     * 2. Valida el correo usando el servicio de validación
     * 3. Si ambas validaciones son exitosas, responde con HTTP 200 OK
     * 4. Si alguna falla, responde con HTTP 400 Bad Request y mensaje de error
     */
    public ResponseEntity<RegistroResponse> registrarUsuario(RegistroRequest request) {
        // Validar que el request no sea nulo
        if (request == null || request.getDni() == null || request.getEmail() == null) {
            RegistroResponse response = new RegistroResponse(false, "Los campos DNI y correo son obligatorios");
            return ResponseEntity.badRequest().body(response);
        }

        String dni = request.getDni();
        String email = request.getEmail();

        // 1. Validar DNI usando Feign Client
        boolean dniValido = false;
        String dniMensaje = "";
        
        try {
            ResponseEntity<Map<String, Object>> dniResponse = validacionClient.validarDni(dni);
            
            if (dniResponse.getStatusCode().is2xxSuccessful() && dniResponse.getBody() != null) {
                Map<String, Object> dniBody = dniResponse.getBody();
                dniValido = Boolean.TRUE.equals(dniBody.get("valido"));
                dniMensaje = (String) dniBody.get("mensaje");
            } else if (dniResponse.getBody() != null) {
                Map<String, Object> dniBody = dniResponse.getBody();
                dniMensaje = (String) dniBody.get("mensaje");
            }
        } catch (FeignException e) {
            // Si Feign lanza una excepción (ej: 400 Bad Request), extraer el mensaje del cuerpo
            if (e.status() == 400 && e.contentUTF8() != null && !e.contentUTF8().isEmpty()) {
                try {
                    ObjectMapper mapper = new ObjectMapper();
                    Map<String, Object> errorBody = mapper.readValue(e.contentUTF8(), Map.class);
                    dniMensaje = (String) errorBody.get("mensaje");
                    dniValido = false;
                } catch (Exception parseException) {
                    dniMensaje = "El DNI no tiene un formato válido";
                    dniValido = false;
                }
            } else {
                dniMensaje = "Error al validar el DNI";
                dniValido = false;
            }
        } catch (Exception e) {
            dniMensaje = "Error al validar el DNI";
            dniValido = false;
        }

        // 2. Validar correo usando Feign Client
        boolean correoValido = false;
        String correoMensaje = "";
        
        try {
            ResponseEntity<Map<String, Object>> correoResponse = validacionClient.validarCorreo(email);
            
            if (correoResponse.getStatusCode().is2xxSuccessful() && correoResponse.getBody() != null) {
                Map<String, Object> correoBody = correoResponse.getBody();
                correoValido = Boolean.TRUE.equals(correoBody.get("valido"));
                correoMensaje = (String) correoBody.get("mensaje");
            } else if (correoResponse.getBody() != null) {
                Map<String, Object> correoBody = correoResponse.getBody();
                correoMensaje = (String) correoBody.get("mensaje");
            }
        } catch (FeignException e) {
            // Si Feign lanza una excepción (ej: 400 Bad Request), extraer el mensaje del cuerpo
            if (e.status() == 400 && e.contentUTF8() != null && !e.contentUTF8().isEmpty()) {
                try {
                    ObjectMapper mapper = new ObjectMapper();
                    Map<String, Object> errorBody = mapper.readValue(e.contentUTF8(), Map.class);
                    correoMensaje = (String) errorBody.get("mensaje");
                    correoValido = false;
                } catch (Exception parseException) {
                    correoMensaje = "El correo no es válido o no pertenece al dominio @pucp.edu.pe";
                    correoValido = false;
                }
            } else {
                correoMensaje = "Error al validar el correo";
                correoValido = false;
            }
        } catch (Exception e) {
            correoMensaje = "Error al validar el correo";
            correoValido = false;
        }

        // 3. Si las validaciones de formato son exitosas, verificar duplicados
        if (dniValido && correoValido) {
            // Verificar si el DNI ya está registrado (duplicado)
            boolean dniDuplicado = false;
            String duplicadoMensaje = "";
            
            try {
                ResponseEntity<Map<String, Object>> existeResponse = validacionClient.existeDni(dni);
                
                if (existeResponse.getStatusCode().is2xxSuccessful() && existeResponse.getBody() != null) {
                    Map<String, Object> existeBody = existeResponse.getBody();
                    dniDuplicado = Boolean.TRUE.equals(existeBody.get("existe"));
                    if (dniDuplicado) {
                        duplicadoMensaje = (String) existeBody.get("mensaje");
                    }
                }
            } catch (FeignException e) {
                // Si Feign lanza una excepción, extraer el mensaje del cuerpo
                if (e.status() >= 400 && e.contentUTF8() != null && !e.contentUTF8().isEmpty()) {
                    try {
                        ObjectMapper mapper = new ObjectMapper();
                        Map<String, Object> errorBody = mapper.readValue(e.contentUTF8(), Map.class);
                        duplicadoMensaje = (String) errorBody.get("mensaje");
                        dniDuplicado = true;
                    } catch (Exception parseException) {
                        duplicadoMensaje = "Error al verificar duplicados del DNI";
                        dniDuplicado = false;
                    }
                } else {
                    duplicadoMensaje = "Error al verificar duplicados del DNI";
                    dniDuplicado = false;
                }
            } catch (Exception e) {
                duplicadoMensaje = "Error al verificar duplicados del DNI";
                dniDuplicado = false;
            }
            
            // Si el DNI está duplicado, devolver error
            if (dniDuplicado) {
                String mensajeError = duplicadoMensaje != null && !duplicadoMensaje.isEmpty() 
                    ? duplicadoMensaje 
                    : "El DNI ya está registrado";
                RegistroResponse response = new RegistroResponse(false, mensajeError);
                return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
            }
            
            // Si no está duplicado, registrar el DNI y responder éxito
            boolean dniRegistrado = false;
            try {
                ResponseEntity<Map<String, Object>> registrarResponse = validacionClient.registrarDni(dni);
                
                if (registrarResponse.getStatusCode().is2xxSuccessful() && registrarResponse.getBody() != null) {
                    Map<String, Object> registrarBody = registrarResponse.getBody();
                    dniRegistrado = Boolean.TRUE.equals(registrarBody.get("exitoso"));
                }
            } catch (FeignException e) {
                // Si falla al registrar, aún así podemos continuar (el DNI ya se validó)
                dniRegistrado = false;
            } catch (Exception e) {
                dniRegistrado = false;
            }
            
            // Ambas validaciones exitosas y DNI no duplicado - HTTP 200 OK
            RegistroResponse response = new RegistroResponse(true, "Validaciones exitosas. El DNI y correo son válidos.");
            return ResponseEntity.ok(response);
        } else {
            // Al menos una validación de formato falló - HTTP 400 Bad Request
            StringBuilder mensajeError = new StringBuilder();
            
            if (!dniValido) {
                mensajeError.append(dniMensaje != null ? dniMensaje : "El DNI no tiene un formato válido");
            }
            
            if (!correoValido) {
                if (mensajeError.length() > 0) {
                    mensajeError.append(". ");
                }
                mensajeError.append(correoMensaje != null ? correoMensaje : "El correo no es válido o no pertenece al dominio @pucp.edu.pe");
            }
            
            RegistroResponse response = new RegistroResponse(false, mensajeError.toString());
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
        }
    }
}

