package com.duoc.adminkafka.web.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

import java.util.Map;

/**
 * POST /topicos.
 *
 * Los tres parametros que pide la rubrica son explicitos: particiones,
 * factor de replicacion y retencion. cleanup.policy permite elegir delete,
 * compact o compact,delete.
 */
public class NuevoTopicoRequest {

    @NotBlank(message = "el nombre es obligatorio")
    @Pattern(regexp = "[a-zA-Z0-9._-]+", message = "el nombre solo admite letras, numeros, punto, guion y guion bajo")
    private String nombre;

    @Min(value = 1, message = "particiones debe ser >= 1")
    @Max(value = 100, message = "particiones no puede superar 100")
    private int particiones = 3;

    @Min(value = 1, message = "replicas debe ser >= 1")
    @Max(value = 10, message = "replicas no puede superar 10")
    private short replicas = 2;

    @Min(value = 1000, message = "retention.ms debe ser >= 1000")
    private Long retencionMs = 604_800_000L;

    @Pattern(regexp = "delete|compact|compact,delete",
            message = "cleanupPolicy debe ser delete, compact o compact,delete")
    private String cleanupPolicy = "delete";

    /** Configuraciones adicionales de topico (se aplican tal cual). */
    private Map<String, String> configuraciones;

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public int getParticiones() {
        return particiones;
    }

    public void setParticiones(int particiones) {
        this.particiones = particiones;
    }

    public short getReplicas() {
        return replicas;
    }

    public void setReplicas(short replicas) {
        this.replicas = replicas;
    }

    public Long getRetencionMs() {
        return retencionMs;
    }

    public void setRetencionMs(Long retencionMs) {
        this.retencionMs = retencionMs;
    }

    public String getCleanupPolicy() {
        return cleanupPolicy;
    }

    public void setCleanupPolicy(String cleanupPolicy) {
        this.cleanupPolicy = cleanupPolicy;
    }

    public Map<String, String> getConfiguraciones() {
        return configuraciones;
    }

    public void setConfiguraciones(Map<String, String> configuraciones) {
        this.configuraciones = configuraciones;
    }
}
