package com.duoc.notificaciones.kafka;

import com.duoc.notificaciones.model.MensajeSolicitud;

/**
 * Traduce el evento Kafka al contrato de dominio que ya usan los servicios.
 *
 * Gracias a esto NotificacionService y AuditoriaService no conocen Kafka ni
 * RabbitMQ: reciben siempre un MensajeSolicitud. La infraestructura de
 * mensajeria queda separada de la logica de negocio.
 */
public final class EventoMapper {

    private EventoMapper() {
    }

    public static MensajeSolicitud aMensajeSolicitud(EventoSolicitudKafka evento) {
        return new MensajeSolicitud(
                evento.evento(),
                evento.solicitudId(),
                evento.tipo(),
                evento.estado(),
                evento.usuarioId(),
                evento.descripcion(),
                evento.timestamp());
    }
}
