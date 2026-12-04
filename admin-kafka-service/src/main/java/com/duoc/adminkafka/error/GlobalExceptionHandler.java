package com.duoc.adminkafka.error;

import org.apache.kafka.common.errors.GroupIdNotFoundException;
import org.apache.kafka.common.errors.GroupNotEmptyException;
import org.apache.kafka.common.errors.InvalidConfigurationException;
import org.apache.kafka.common.errors.InvalidReplicationFactorException;
import org.apache.kafka.common.errors.InvalidRequestException;
import org.apache.kafka.common.errors.InvalidTopicException;
import org.apache.kafka.common.errors.TopicAuthorizationException;
import org.apache.kafka.common.errors.TopicExistsException;
import org.apache.kafka.common.errors.UnknownTopicOrPartitionException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.NoSuchElementException;

/**
 * Traduce errores del AdminClient a HTTP:
 *   400  datos invalidos (validacion, configuracion o topico invalido)
 *   403  sin permisos en el cluster
 *   404  topico o grupo inexistente
 *   409  conflicto (topico ya existe, grupo con consumidores activos)
 *   503  Kafka no responde
 *   500  cualquier otra falla
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> validacion(MethodArgumentNotValidException e) {
        Map<String, String> campos = new LinkedHashMap<>();
        e.getBindingResult().getFieldErrors()
                .forEach(error -> campos.put(error.getField(), error.getDefaultMessage()));
        Map<String, Object> body = cuerpo(HttpStatus.BAD_REQUEST, "datos invalidos");
        body.put("campos", campos);
        return ResponseEntity.badRequest().body(body);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, Object>> jsonInvalido(HttpMessageNotReadableException e) {
        return ResponseEntity.badRequest()
                .body(cuerpo(HttpStatus.BAD_REQUEST, "JSON malformado: " + e.getMostSpecificCause().getMessage()));
    }

    @ExceptionHandler(NoSuchElementException.class)
    public ResponseEntity<Map<String, Object>> noEncontrado(NoSuchElementException e) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(cuerpo(HttpStatus.NOT_FOUND, e.getMessage()));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> invalido(IllegalArgumentException e) {
        return ResponseEntity.badRequest()
                .body(cuerpo(HttpStatus.BAD_REQUEST, e.getMessage()));
    }

    @ExceptionHandler(KafkaAdminException.class)
    public ResponseEntity<Map<String, Object>> kafka(KafkaAdminException e) {
        Throwable causa = e.getCause() != null ? e.getCause() : e;

        if (causa instanceof TopicExistsException) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(cuerpo(HttpStatus.CONFLICT, "el topico ya existe: " + causa.getMessage()));
        }
        if (causa instanceof UnknownTopicOrPartitionException || causa instanceof GroupIdNotFoundException) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(cuerpo(HttpStatus.NOT_FOUND, causa.getMessage()));
        }
        if (causa instanceof GroupNotEmptyException) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(cuerpo(HttpStatus.CONFLICT, "el grupo tiene consumidores activos"));
        }
        if (causa instanceof InvalidTopicException
                || causa instanceof InvalidConfigurationException
                || causa instanceof InvalidReplicationFactorException
                || causa instanceof InvalidRequestException) {
            return ResponseEntity.badRequest()
                    .body(cuerpo(HttpStatus.BAD_REQUEST, causa.getMessage()));
        }
        if (causa instanceof TopicAuthorizationException) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(cuerpo(HttpStatus.FORBIDDEN, "sin permisos sobre el topico"));
        }
        if (causa instanceof org.apache.kafka.common.errors.TimeoutException
                || causa instanceof java.util.concurrent.TimeoutException) {
            log.warn("kafka no respondio: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(cuerpo(HttpStatus.SERVICE_UNAVAILABLE,
                            "Kafka no responde; verifica que el cluster este arriba"));
        }

        log.error("error de Kafka no controlado", e);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(cuerpo(HttpStatus.INTERNAL_SERVER_ERROR, "error de Kafka: " + causa.getMessage()));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> errorInterno(Exception e) {
        log.error("error no controlado en admin-kafka-service", e);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(cuerpo(HttpStatus.INTERNAL_SERVER_ERROR, "error interno: " + e.getMessage()));
    }

    private Map<String, Object> cuerpo(HttpStatus estado, String mensaje) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("timestamp", Instant.now().toString());
        body.put("status", estado.value());
        body.put("error", estado.getReasonPhrase());
        body.put("message", mensaje);
        return body;
    }
}
