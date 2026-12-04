package com.duoc.notificaciones.notificacion;

import com.duoc.notificaciones.kafka.EventoMapper;
import com.duoc.notificaciones.kafka.EventoSolicitudKafka;
import com.duoc.notificaciones.kafka.IdempotenciaKafka;
import com.duoc.notificaciones.model.MensajeSolicitud;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Consumidor Kafka del dominio NOTIFICACION.
 *
 * Group id propio (notificaciones-kafka): comparte el topico de eventos con
 * auditoria y analitica, pero cada grupo recibe todas las particiones. Asi un
 * fallo en notificaciones no bloquea la auditoria.
 *
 * La logica de negocio sigue en NotificacionService: este adaptador solo
 * deserializa, deduplica y delega.
 */
@Component
public class NotificacionKafkaConsumer {

    private static final Logger log = LoggerFactory.getLogger(NotificacionKafkaConsumer.class);

    private final NotificacionService notificacionService;
    private final IdempotenciaKafka idempotencia;

    public NotificacionKafkaConsumer(NotificacionService notificacionService,
                                     IdempotenciaKafka idempotencia) {
        this.notificacionService = notificacionService;
        this.idempotencia = idempotencia;
    }

    @KafkaListener(
            topics = "${mensajeria.kafka.topic-eventos}",
            groupId = "${mensajeria.kafka.grupos.notificaciones}",
            concurrency = "${mensajeria.kafka.concurrencia:3}")
    public void onEvento(ConsumerRecord<String, EventoSolicitudKafka> record) {
        EventoSolicitudKafka evento = record.value();

        if (!idempotencia.primeraVez("notificacion", evento.eventId())) {
            log.debug("[kafka][notificacion] evento duplicado {} ignorado", evento.eventId());
            return;
        }

        log.info("[kafka][notificacion] {} solicitud #{} (particion={}, offset={})",
                evento.evento(), evento.solicitudId(), record.partition(), record.offset());

        MensajeSolicitud mensaje = EventoMapper.aMensajeSolicitud(evento);
        switch (evento.evento()) {
            case "solicitud.creada" -> notificacionService.registrarCreacion(mensaje);
            case "solicitud.evaluada" -> notificacionService.registrarEvaluacion(mensaje);
            default -> log.debug("[kafka][notificacion] evento '{}' sin accion de notificacion",
                    evento.evento());
        }
    }
}
