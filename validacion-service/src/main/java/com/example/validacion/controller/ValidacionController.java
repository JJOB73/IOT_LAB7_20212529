package com.example.validacion.controller;

import com.example.validacion.service.ValidacionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/validar")
public class ValidacionController {

    @Autowired
    private ValidacionService validacionService;

    /**
     * Endpoint GET para validar DNI
     * GET /validar/dni/{dni}
     */
    @GetMapping("/dni/{dni}")
    public ResponseEntity<Map<String, Object>> validarDni(@PathVariable String dni) {
        Map<String, Object> response = new HashMap<>();
        
        boolean esValido = validacionService.validarDni(dni);
        
        response.put("valido", esValido);
        
        if (esValido) {
            response.put("mensaje", "El DNI tiene un formato válido");
            return ResponseEntity.ok(response);
        } else {
            response.put("mensaje", "El DNI no tiene un formato válido. Debe tener 8 caracteres y todos deben ser números.");
            return ResponseEntity.badRequest().body(response);
        }
    }

    /**
     * Endpoint GET para validar correo electrónico
     * GET /validar/correo/{correo}
     */
    @GetMapping("/correo/{correo}")
    public ResponseEntity<Map<String, Object>> validarCorreo(@PathVariable String correo) {
        Map<String, Object> response = new HashMap<>();
        
        boolean esValido = validacionService.validarCorreo(correo);
        
        response.put("valido", esValido);
        
        if (esValido) {
            response.put("mensaje", "El correo tiene un formato válido y pertenece al dominio @pucp.edu.pe");
            return ResponseEntity.ok(response);
        } else {
            response.put("mensaje", "El correo no tiene un formato válido o no pertenece al dominio @pucp.edu.pe");
            return ResponseEntity.badRequest().body(response);
        }
    }

    /**
     * Endpoint GET para verificar si un DNI ya está registrado (duplicado)
     * GET /validar/dni/existe/{dni}
     */
    @GetMapping("/dni/existe/{dni}")
    public ResponseEntity<Map<String, Object>> existeDni(@PathVariable String dni) {
        Map<String, Object> response = new HashMap<>();
        
        boolean existe = validacionService.existeDni(dni);
        
        response.put("existe", existe);
        
        if (existe) {
            response.put("mensaje", "El DNI ya está registrado");
            return ResponseEntity.ok(response);
        } else {
            response.put("mensaje", "El DNI no está registrado");
            return ResponseEntity.ok(response);
        }
    }

    /**
     * Endpoint POST para registrar un DNI en el sistema
     * POST /validar/dni/registrar/{dni}
     */
    @PostMapping("/dni/registrar/{dni}")
    public ResponseEntity<Map<String, Object>> registrarDni(@PathVariable String dni) {
        Map<String, Object> response = new HashMap<>();
        
        boolean registrado = validacionService.registrarDni(dni);
        
        if (registrado) {
            response.put("exitoso", true);
            response.put("mensaje", "DNI registrado exitosamente");
            return ResponseEntity.ok(response);
        } else {
            response.put("exitoso", false);
            response.put("mensaje", "El DNI ya estaba registrado");
            return ResponseEntity.badRequest().body(response);
        }
    }
}

