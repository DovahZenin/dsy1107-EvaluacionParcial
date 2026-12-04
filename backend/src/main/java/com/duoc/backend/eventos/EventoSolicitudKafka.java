package com.duoc.backend.eventos;

/**
 * Contrato del evento que viaja por Kafka (JSON).
 *
 * Es un DTO plano e inmutable (record) y agrega dos cosas que el mensaje de
 * Rabbit no tenia: eventId (para idempotencia en los consumidores) y version
 * (para evolucionar el contrato sin romper consumidores antiguos).
 *
 * La validacion vive en el constructor compacto: cualquier evento invalido se
 * rechaza en el productor y, si llega corrupto al consumidor, el deserializador
 * lo envia al DLT en lugar de procesarlo a medias.
 */
public record EventoSolicitudKafka(
        String eventId,
        String evento,
        Long solicitudId,
        String tipo,
        String estado,
        String usuarioId,
        String descripcion,
        String comentarioAprobador,
        String timestamp,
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
