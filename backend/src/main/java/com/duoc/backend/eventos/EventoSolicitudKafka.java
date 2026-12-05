package com.duoc.backend.eventos;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * Contrato del evento que viaja por Kafka (JSON).
 *
 * Es un DTO plano e inmutable (record) y agrega dos cosas que el mensaje de
 * Rabbit no tenia: eventId (para idempotencia en los consumidores) y version
 * (para evolucionar el contrato sin romper consumidores antiguos).
 *
 * La validacion declarativa usa Bean Validation (@NotBlank/@NotNull/@Min) y los
 * consumidores la aplican con @Valid. El constructor compacto se mantiene como
 * segunda barrera: si alguien construye el record sin pasar por el validador
 * (o el payload llega corrupto), el evento invalido se rechaza igual y termina
 * en el DLT en lugar de procesarse a medias.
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
