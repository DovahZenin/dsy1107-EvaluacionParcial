package com.duoc.notificaciones.kafka;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * Contrato del evento Kafka. Debe coincidir con el record del backend.
 *
 * Bean Validation (@NotBlank/@NotNull/@Min) es la validacion declarativa que el
 * listener aplica con @Valid. El constructor compacto se mantiene como segunda
 * barrera: si el payload llega incompleto, Jackson falla al construir el record
 * y el mensaje termina en el DLT en lugar de procesarse con datos nulos.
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
