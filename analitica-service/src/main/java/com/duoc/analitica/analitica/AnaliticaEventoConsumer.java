package com.duoc.analitica.analitica;

import com.duoc.analitica.kafka.EventoSolicitudKafka;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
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
    public void onEvento(ConsumerRecord<String, EventoSolicitudKafka> record) {
        EventoSolicitudKafka evento = record.value();
        log.debug("[analitica] recibido {} de {}-{} offset {}",
                evento.evento(), record.topic(), record.partition(), record.offset());
        analiticaService.procesar(evento);
    }
}
