package com.duoc.notificaciones.auditoria;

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
 * Consumidor Kafka del dominio AUDITORIA.
 *
 * Group id distinto al de notificacion (auditoria-kafka) para que ambos
 * reciban todos los eventos del topico: es el mismo patron fan-out que ya usa
 * el binding "solicitud.*" en RabbitMQ, pero con consumer groups de Kafka.
 */
@Component
public class AuditoriaKafkaConsumer {

    private static final Logger log = LoggerFactory.getLogger(AuditoriaKafkaConsumer.class);

    private final AuditoriaService auditoriaService;
    private final IdempotenciaKafka idempotencia;

    public AuditoriaKafkaConsumer(AuditoriaService auditoriaService,
                                  IdempotenciaKafka idempotencia) {
        this.auditoriaService = auditoriaService;
        this.idempotencia = idempotencia;
    }

    @KafkaListener(
            topics = "${mensajeria.kafka.topic-eventos}",
            groupId = "${mensajeria.kafka.grupos.auditoria}",
            concurrency = "${mensajeria.kafka.concurrencia:3}")
    public void onEvento(
            @Valid @Payload EventoSolicitudKafka evento,
            @Header(name = KafkaHeaders.RECEIVED_TOPIC) String topico,
            @Header(name = KafkaHeaders.RECEIVED_PARTITION) int particion,
            @Header(name = KafkaHeaders.OFFSET) long offset) {

        try (ContextoCorrelacion ctx = ContextoCorrelacion.abrir(
                evento.eventId(), evento.eventId(), evento.solicitudId(),
                topico, particion, offset)) {

            if (!idempotencia.primeraVez("auditoria", evento.eventId())) {
                log.debug("[kafka][auditoria] evento duplicado {} ignorado", evento.eventId());
                return;
            }

            log.info("[kafka][auditoria] {} solicitud #{} (particion={}, offset={})",
                    evento.evento(), evento.solicitudId(), particion, offset);

            MensajeSolicitud mensaje = EventoMapper.aMensajeSolicitud(evento);
            auditoriaService.registrarEvento(mensaje);
        }
    }
}
