package com.example.validacion.service;

import org.springframework.stereotype.Service;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class ValidacionService {

    private static final String DOMINIO_PUCP = "@pucp.edu.pe";
    private static final int LONGITUD_DNI = 8;
    
    // Almacenamiento en memoria de DNIs registrados (usando ConcurrentHashMap para thread-safety)
    private final Set<String> dnisRegistrados = ConcurrentHashMap.newKeySet();

    /**
     * Valida que el DNI tenga exactamente 8 caracteres y que todos sean números
     * 
     * @param dni DNI a validar
     * @return true si el DNI es válido, false en caso contrario
     */
    public boolean validarDni(String dni) {
        if (dni == null || dni.isEmpty()) {
            return false;
        }

        // Verificar que tenga exactamente 8 caracteres
        if (dni.length() != LONGITUD_DNI) {
            return false;
        }

        // Verificar que todos los caracteres sean números
        try {
            Long.parseLong(dni);
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    /**
     * Valida que el correo electrónico termine en @pucp.edu.pe
     * 
     * @param correo Correo electrónico a validar
     * @return true si el correo es válido, false en caso contrario
     */
    public boolean validarCorreo(String correo) {
        if (correo == null || correo.isEmpty()) {
            return false;
        }

        // Verificar que termine con @pucp.edu.pe
        return correo.endsWith(DOMINIO_PUCP);
    }

    /**
     * Verifica si un DNI ya está registrado (duplicado)
     * 
     * @param dni DNI a verificar
     * @return true si el DNI ya está registrado, false en caso contrario
     */
    public boolean existeDni(String dni) {
        if (dni == null || dni.isEmpty()) {
            return false;
        }
        
        // Verificar si el DNI ya está en el conjunto de DNIs registrados
        return dnisRegistrados.contains(dni);
    }

    /**
     * Registra un DNI en el sistema (marca como ya usado)
     * 
     * @param dni DNI a registrar
     * @return true si se registró exitosamente, false si ya estaba registrado
     */
    public boolean registrarDni(String dni) {
        if (dni == null || dni.isEmpty()) {
            return false;
        }
        
        // Intentar agregar el DNI al conjunto (retorna false si ya existía)
        return dnisRegistrados.add(dni);
    }
}

