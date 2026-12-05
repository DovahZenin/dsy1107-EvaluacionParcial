package com.duoc.analitica.kafka;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * Evento de dominio publicado por el backend en "solicitudes.eventos".
 * Debe coincidir con el record del backend y de notificaciones-service.
 *
 * Bean Validation (@NotBlank/@NotNull/@Min) se aplica en el listener con @Valid;
 * el constructor compacto se conserva como segunda barrera para el DLT.
 */
public record EventoSolicitudKafka(
        @NotBlank(message = "eventId obligatorio")
        String eventId,
        @NotBlank(message = "evento obligatorio")
        String evento,
        @NotNull(message = "solicitudId obligatorio")
        @Min(value = 1, message = "solicitudId debe ser >= 1")
        Long solicitudId,
        String tipo,
        String estado,
        String usuarioId,
        String descripcion,
        String comentarioAprobador,
        String timestamp,
        @Min(value = 1, message = "version debe ser >= 1")
        int version) {

    public static final int VERSION_ACTUAL = 1;

    public EventoSolicitudKafka {
        if (eventId == null || eventId.isBlank()) {
            throw new IllegalArgumentException("eventId obligatorio");
        }
        if (evento == null || evento.isBlank()) {
            throw new IllegalArgumentException("evento obligatorio");
        }
        if (solicitudId == null) {
            throw new IllegalArgumentException("solicitudId obligatorio");
        }
        if (version <= 0) {
            version = VERSION_ACTUAL;
        }
    }
}
