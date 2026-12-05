package com.duoc.analitica.analitica;

import com.duoc.analitica.kafka.ContextoCorrelacion;
import com.duoc.analitica.kafka.EventoSolicitudKafka;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

/**
 * Consumidor del topico de eventos de dominio (group "analitica-kafka").
 *
 * Con 3 particiones y concurrencia 3, cada instancia de este servicio toma una
 * particion: si se levantan varias instancias, Kafka reparte las particiones
 * entre ellas y rebalancea solo cuando una cae (resiliencia horizontal).
 */
@Component
public class AnaliticaEventoConsumer {

    private static final Logger log = LoggerFactory.getLogger(AnaliticaEventoConsumer.class);

    private final AnaliticaService analiticaService;

    public AnaliticaEventoConsumer(AnaliticaService analiticaService) {
        this.analiticaService = analiticaService;
    }

    @KafkaListener(
            topics = "${mensajeria.kafka.topic-eventos}",
            groupId = "${mensajeria.kafka.grupos.analitica}",
            containerFactory = "eventosContainerFactory")
    public void onEvento(
            @Valid @Payload EventoSolicitudKafka evento,
            @Header(name = KafkaHeaders.RECEIVED_TOPIC) String topico,
            @Header(name = KafkaHeaders.RECEIVED_PARTITION) int particion,
            @Header(name = KafkaHeaders.OFFSET) long offset) {

        try (ContextoCorrelacion ctx = ContextoCorrelacion.abrir(
                evento.eventId(), evento.eventId(), evento.solicitudId(),
                topico, particion, offset)) {
            log.debug("[analitica] recibido {} de {}-{} offset {}",
                    evento.evento(), topico, particion, offset);
            analiticaService.procesar(evento);
        }
    }
}
