package com.duoc.analitica.analitica;

import com.duoc.analitica.kafka.ContextoCorrelacion;
import com.duoc.analitica.kafka.ResumenAnaliticaKafka;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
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
    public void onResumen(
            @Valid @Payload ResumenAnaliticaKafka snapshot,
            @Header(name = KafkaHeaders.RECEIVED_TOPIC) String topico,
            @Header(name = KafkaHeaders.RECEIVED_PARTITION) int particion,
            @Header(name = KafkaHeaders.OFFSET) long offset) {

        try (ContextoCorrelacion ctx = ContextoCorrelacion.abrir(
                snapshot.eventId(), snapshot.eventId(), snapshot.ultimaSolicitudId(),
                topico, particion, offset)) {
            resumen.aplicarResumen(snapshot);
            log.info("[analitica][resumen] snapshot total={} leido de {}-{} offset {}",
                    snapshot.totalEventos(), topico, particion, offset);
        }
    }
}
