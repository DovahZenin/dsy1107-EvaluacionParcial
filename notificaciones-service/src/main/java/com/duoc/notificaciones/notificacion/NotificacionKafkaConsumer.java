package com.duoc.notificaciones.notificacion;

import com.duoc.notificaciones.kafka.ContextoCorrelacion;
import com.duoc.notificaciones.kafka.EventoMapper;
import com.duoc.notificaciones.kafka.EventoSolicitudKafka;
import com.duoc.notificaciones.kafka.IdempotenciaKafka;
import com.duoc.notificaciones.model.MensajeSolicitud;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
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
    public void onEvento(
            @Valid @Payload EventoSolicitudKafka evento,
            @Header(name = KafkaHeaders.RECEIVED_TOPIC) String topico,
            @Header(name = KafkaHeaders.RECEIVED_PARTITION) int particion,
            @Header(name = KafkaHeaders.OFFSET) long offset) {

        try (ContextoCorrelacion ctx = ContextoCorrelacion.abrir(
                evento.eventId(), evento.eventId(), evento.solicitudId(),
                topico, particion, offset)) {

            if (!idempotencia.primeraVez("notificacion", evento.eventId())) {
                log.debug("[kafka][notificacion] evento duplicado {} ignorado", evento.eventId());
                return;
            }

            log.info("[kafka][notificacion] {} solicitud #{} (particion={}, offset={})",
                    evento.evento(), evento.solicitudId(), particion, offset);

            MensajeSolicitud mensaje = EventoMapper.aMensajeSolicitud(evento);
            switch (evento.evento()) {
                case "solicitud.creada" -> notificacionService.registrarCreacion(mensaje);
                case "solicitud.evaluada" -> notificacionService.registrarEvaluacion(mensaje);
                default -> log.debug("[kafka][notificacion] evento '{}' sin accion de notificacion",
                        evento.evento());
            }
        }
    }
}
