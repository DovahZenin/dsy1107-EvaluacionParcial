package com.duoc.analitica.web;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.NoSuchElementException;

/**
 * Errores de la API de analitica: 400 para parametros invalidos y 500 para el
 * resto, siempre con un cuerpo JSON legible.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> datosInvalidos(IllegalArgumentException e) {
        return cuerpo(HttpStatus.BAD_REQUEST, e.getMessage());
    }

    @ExceptionHandler(NoSuchElementException.class)
    public ResponseEntity<Map<String, Object>> noEncontrado(NoSuchElementException e) {
        return cuerpo(HttpStatus.NOT_FOUND, e.getMessage());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> errorInterno(Exception e) {
        log.error("error no controlado en analitica-service", e);
        return cuerpo(HttpStatus.INTERNAL_SERVER_ERROR, "error interno: " + e.getMessage());
    }

    private ResponseEntity<Map<String, Object>> cuerpo(HttpStatus estado, String mensaje) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("timestamp", Instant.now().toString());
        body.put("status", estado.value());
        body.put("error", estado.getReasonPhrase());
        body.put("message", mensaje);
        return ResponseEntity.status(estado).body(body);
    }
}
