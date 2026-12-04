package com.duoc.adminkafka.web.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;

import java.util.Map;

/**
 * PATCH /topicos/{nombre}.
 *
 * En Kafka las particiones solo pueden crecer, nunca reducirse. La validacion
 * de que el nuevo valor sea mayor se hace en el servicio, comparando con el
 * estado actual del topico.
 */
public class ActualizarTopicoRequest {

    @Min(value = 1, message = "particiones debe ser >= 1")
    private Integer particiones;

    @Min(value = 1000, message = "retention.ms debe ser >= 1000")
    private Long retencionMs;

    @Pattern(regexp = "delete|compact|compact,delete",
            message = "cleanupPolicy debe ser delete, compact o compact,delete")
    private String cleanupPolicy;

    /** Configuraciones arbitrarias para cambiar (cleanup.policy, min.insync.replicas, etc.). */
    private Map<String, String> configuraciones;

    public Integer getParticiones() {
        return particiones;
    }

    public void setParticiones(Integer particiones) {
        this.particiones = particiones;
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
