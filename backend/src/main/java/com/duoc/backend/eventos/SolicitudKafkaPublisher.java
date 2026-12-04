package com.duoc.backend.eventos;

import com.duoc.backend.config.KafkaTopicsProperties;
import com.duoc.backend.model.Solicitud;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Publica los eventos de dominio en el topico Kafka "solicitudes.eventos".
 *
 * Decisiones de diseno:
 *  - La clave del mensaje es el id de la solicitud: todos los eventos de una
 *    misma solicitud caen en la misma particion y conservan el orden.
 *  - El envio es asincrono (KafkaTemplate devuelve un future). Si el broker no
 *    esta disponible solo se registra un warning: la creacion/evaluacion de la
 *    solicitud no depende de Kafka (igual que la publicacion Rabbit).
 *  - El eventId permite a los consumidores deduplicar (entrega at-least-once).
 *  - Los nombres de topico salen de mensajeria.kafka, no estan a mano aqui.
 */
@Component
public class SolicitudKafkaPublisher {

    private static final Logger log = LoggerFactory.getLogger(SolicitudKafkaPublisher.class);

    private final KafkaTemplate<String, EventoSolicitudKafka> kafkaTemplate;
    private final KafkaTopicsProperties props;

    public SolicitudKafkaPublisher(KafkaTemplate<String, EventoSolicitudKafka> kafkaTemplate,
                                   KafkaTopicsProperties props) {
        this.kafkaTemplate = kafkaTemplate;
        this.props = props;
    }

    public void publicarCreada(Solicitud solicitud) {
        publicar("solicitud.creada", solicitud);
    }

    public void publicarEvaluada(Solicitud solicitud) {
        publicar("solicitud.evaluada", solicitud);
    }

    public void publicarEliminada(Solicitud solicitud) {
        publicar("solicitud.eliminada", solicitud);
    }

    private void publicar(String evento, Solicitud solicitud) {
        EventoSolicitudKafka mensaje = construir(evento, solicitud);
        String clave = String.valueOf(solicitud.getId());

        try {
            kafkaTemplate.send(props.getTopicEventos(), clave, mensaje)
                    .whenComplete((resultado, error) -> {
                        if (error != null) {
                            log.warn("[kafka] no se pudo publicar {} de la solicitud #{} (broker no disponible): {}",
                                    evento, solicitud.getId(), error.getMessage());
                            return;
                        }
                        if (resultado != null && resultado.getRecordMetadata() != null) {
                            log.info("[kafka] evento {} publicado para la solicitud #{} (particion={}, offset={})",
                                    evento, solicitud.getId(),
                                    resultado.getRecordMetadata().partition(),
                                    resultado.getRecordMetadata().offset());
                        }
                    });
        } catch (RuntimeException e) {
            // Serializacion o productor cerrado: se degrada sin romper el negocio.
            log.warn("[kafka] envio descartado para {} de la solicitud #{}: {}",
                    evento, solicitud.getId(), e.getMessage());
        }
    }

    private EventoSolicitudKafka construir(String evento, Solicitud solicitud) {
        return new EventoSolicitudKafka(
                UUID.randomUUID().toString(),
                evento,
                solicitud.getId(),
                solicitud.getTipo() != null ? solicitud.getTipo().name() : null,
                solicitud.getEstado() != null ? solicitud.getEstado().name() : null,
                solicitud.getUsuarioId(),
                solicitud.getDescripcion(),
                solicitud.getComentarioAprobador(),
                solicitud.getFechaCreacion() != null ? solicitud.getFechaCreacion().toString() : null,
                EventoSolicitudKafka.VERSION_ACTUAL);
    }
}
