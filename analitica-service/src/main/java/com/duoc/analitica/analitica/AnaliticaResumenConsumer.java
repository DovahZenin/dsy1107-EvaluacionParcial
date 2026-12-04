package com.duoc.analitica.analitica;

import com.duoc.analitica.kafka.ResumenAnaliticaKafka;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Consumidor del topico compactado de agregados (group "analitica-resumen-kafka").
 *
 * Es la prueba de que el snapshot que publica analitica-service viaja por Kafka:
 * el servicio se suscribe a su propio topico como lo haria cualquier otro
 * consumidor (un tablero, otro microservicio, kafka-ui) y guarda el ultimo
 * resumen recibido.
 */
@Component
public class AnaliticaResumenConsumer {

    private static final Logger log = LoggerFactory.getLogger(AnaliticaResumenConsumer.class);

    private final ResumenAnalitica resumen;

    public AnaliticaResumenConsumer(ResumenAnalitica resumen) {
        this.resumen = resumen;
    }

    @KafkaListener(
            topics = "${mensajeria.kafka.topic-analitica}",
            groupId = "${mensajeria.kafka.grupos.resumen}",
            containerFactory = "resumenContainerFactory")
    public void onResumen(ConsumerRecord<String, ResumenAnaliticaKafka> record) {
        ResumenAnaliticaKafka snapshot = record.value();
        resumen.aplicarResumen(snapshot);
        log.info("[analitica][resumen] snapshot clave={} total={} leido de {}-{} offset {}",
                record.key(), snapshot.totalEventos(), record.topic(),
                record.partition(), record.offset());
    }
}
