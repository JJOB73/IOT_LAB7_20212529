package com.example.registro.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;

import java.util.Map;

/**
 * Cliente Feign para comunicarse con el servicio de validación
 * El nombre "validacion-service" debe coincidir con el nombre registrado en Eureka
 */
@FeignClient(name = "validacion-service")
public interface ValidacionClient {

    /**
     * Llama al endpoint GET /validar/dni/{dni} del servicio de validación
     * 
     * @param dni DNI a validar
     * @return ResponseEntity con la respuesta de validación
     */
    @GetMapping("/validar/dni/{dni}")
    ResponseEntity<Map<String, Object>> validarDni(@PathVariable String dni);

    /**
     * Llama al endpoint GET /validar/correo/{correo} del servicio de validación
     * 
     * @param correo Correo electrónico a validar
     * @return ResponseEntity con la respuesta de validación
     */
    @GetMapping("/validar/correo/{correo}")
    ResponseEntity<Map<String, Object>> validarCorreo(@PathVariable String correo);

    /**
     * Llama al endpoint GET /validar/dni/existe/{dni} del servicio de validación
     * para verificar si un DNI ya está registrado (duplicado)
     * 
     * @param dni DNI a verificar
     * @return ResponseEntity con la respuesta de verificación
     */
    @GetMapping("/validar/dni/existe/{dni}")
    ResponseEntity<Map<String, Object>> existeDni(@PathVariable String dni);

    /**
     * Llama al endpoint POST /validar/dni/registrar/{dni} del servicio de validación
     * para registrar un DNI en el sistema
     * 
     * @param dni DNI a registrar
     * @return ResponseEntity con la respuesta de registro
     */
    @PostMapping("/validar/dni/registrar/{dni}")
    ResponseEntity<Map<String, Object>> registrarDni(@PathVariable String dni);
}

