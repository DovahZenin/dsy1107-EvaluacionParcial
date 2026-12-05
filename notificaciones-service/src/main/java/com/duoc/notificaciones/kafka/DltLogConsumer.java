package com.duoc.notificaciones.kafka;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

/**
 * Registra en el log los mensajes que llegaron al Dead Letter Topic.
 *
 * Este consumidor es la ultima red de seguridad: si un evento no se pudo
 * procesar (payload invalido, excepcion de negocio o reintentos agotados),
 * queda aqui con su topico/particion/offset originales y la excepcion.
 *
 * Usa el deserializador de bytes para poder loguear incluso payloads que no son
 * JSON valido.
 */
@Component
public class DltLogConsumer {

    private static final Logger log = LoggerFactory.getLogger(DltLogConsumer.class);

    @KafkaListener(
            topics = "${mensajeria.kafka.topic-dlt}",
            groupId = "${mensajeria.kafka.grupos.dlt}",
            containerFactory = "dltContainerFactory")
    public void onMensajeMuerto(
            ConsumerRecord<String, byte[]> record,
            @Header(name = KafkaHeaders.DLT_EXCEPTION_FQCN, required = false) String excepcion,
            @Header(name = KafkaHeaders.DLT_EXCEPTION_MESSAGE, required = false) String mensajeError,
            @Header(name = KafkaHeaders.DLT_ORIGINAL_TOPIC, required = false) String topicoOriginal,
            @Header(name = KafkaHeaders.DLT_ORIGINAL_PARTITION, required = false) Integer particionOriginal,
            @Header(name = KafkaHeaders.DLT_ORIGINAL_OFFSET, required = false) Long offsetOriginal) {

        String payload = record.value() == null
                ? "null"
                : new String(record.value(), StandardCharsets.UTF_8);
        String correlacion = record.key() != null
                ? record.key()
                : topicoOriginal + "-" + particionOriginal + "-" + offsetOriginal;

        try (ContextoCorrelacion ctx = ContextoCorrelacion.abrir(
                correlacion, correlacion, null, topicoOriginal, particionOriginal, offsetOriginal)) {
            log.error("[kafka][DLT] mensaje no entregado: topico={} particion={} offset={} clave={} error={}: {} payload={}",
                    topicoOriginal, particionOriginal, offsetOriginal, record.key(),
                    excepcion, mensajeError, payload);
        }
    }
}
