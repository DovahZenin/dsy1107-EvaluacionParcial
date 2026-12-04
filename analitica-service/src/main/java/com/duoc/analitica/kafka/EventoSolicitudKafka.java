package com.duoc.analitica.kafka;

/**
 * Evento de dominio publicado por el backend en "solicitudes.eventos".
 * Debe coincidir con el record del backend y de notificaciones-service.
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
