package com.duoc.notificaciones.kafka;

/**
 * Contrato del evento Kafka. Debe coincidir con el record del backend.
 *
 * La validacion en el constructor compacto es intencional: si el payload llega
 * incompleto, Jackson falla al construir el record y el mensaje termina en el
 * DLT en lugar de procesarse con datos nulos.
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
