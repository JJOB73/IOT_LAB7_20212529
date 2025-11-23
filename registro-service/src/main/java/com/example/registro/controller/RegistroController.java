package com.example.registro.controller;

import com.example.registro.client.ValidacionClient;
import com.example.registro.dto.RegistroRequest;
import com.example.registro.dto.RegistroResponse;
import com.example.registro.service.RegistroService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/registro")
@CrossOrigin(origins = "*")
public class RegistroController {

    @Autowired
    private RegistroService registroService;

    /**
     * Endpoint POST /registro que será consumido por la app Android
     * Recibe JSON con DNI y correo, valida ambos y responde con éxito o error
     */
    @PostMapping
    public ResponseEntity<RegistroResponse> registrar(@RequestBody RegistroRequest request) {
        return registroService.registrarUsuario(request);
    }
}

