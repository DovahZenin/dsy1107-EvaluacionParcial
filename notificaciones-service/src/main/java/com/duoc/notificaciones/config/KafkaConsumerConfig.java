package com.duoc.notificaciones.config;

import com.duoc.notificaciones.model.NoReintentableException;
import jakarta.validation.ConstraintViolationException;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.errors.SerializationException;
import org.apache.kafka.common.serialization.ByteArrayDeserializer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.kafka.KafkaProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.ContainerProperties;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.ExponentialBackOffWithMaxRetries;
import org.springframework.kafka.support.serializer.DeserializationException;
import org.springframework.messaging.handler.annotation.support.MethodArgumentNotValidException;
import org.springframework.util.backoff.FixedBackOff;

import java.util.HashMap;
import java.util.Map;

/**
 * Politica de errores de los consumidores Kafka.
 *
 * Flujo ante un fallo:
 *   1. Reintenta hasta 3 veces con backoff exponencial (1s, 2s, 4s).
 *   2. Si el error es de negocio (NoReintentableException), de payload
 *      (IllegalArgumentException) o de deserializacion (SerializationException),
 *      NO reintenta: lo manda directo al DLT.
 *   3. DeadLetterPublishingRecoverer publica en solicitudes.eventos.DLT con las
 *      cabeceras kafka_dlt-* (topico, particion, offset y excepcion originales).
 *   4. DltLogConsumer lo registra en el log: ningun mensaje muerto se pierde en
 *      silencio.
 *
 * El DLT se consume con ByteArrayDeserializer para que un payload que ni
 * siquiera es JSON se pueda loguear tal cual, sin volver a fallar en bucle.
 */
@Configuration
public class KafkaConsumerConfig {

    private static final Logger log = LoggerFactory.getLogger(KafkaConsumerConfig.class);

    @Bean
    public DefaultErrorHandler kafkaErrorHandler(KafkaTemplate<?, ?> kafkaTemplate,
                                                 KafkaTopicsProperties props) {
        DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(
                kafkaTemplate,
                (record, excepcion) -> new TopicPartition(props.getTopicDlt(), -1));

        ExponentialBackOffWithMaxRetries backoff = new ExponentialBackOffWithMaxRetries(3);
        backoff.setInitialInterval(1_000L);
        backoff.setMultiplier(2.0);
        backoff.setMaxInterval(4_000L);

        DefaultErrorHandler handler = new DefaultErrorHandler(recoverer, backoff);
        handler.addNotRetryableExceptions(
                IllegalArgumentException.class,
                NoReintentableException.class,
                SerializationException.class,
                DeserializationException.class,
                // @Valid sobre el payload: un DTO invalido va directo al DLT.
                MethodArgumentNotValidException.class,
                ConstraintViolationException.class);
        handler.setRetryListeners((record, excepcion, intento) ->
                log.warn("[kafka] fallo en intento {} de {}-{} offset {}: {}",
                        intento, record.topic(), record.partition(), record.offset(),
                        excepcion.getMessage()));
        return handler;
    }

    // ------------------------------------------------------------------
    // DLT: consumidor tolerante (bytes crudos, sin deserializador JSON)
    // ------------------------------------------------------------------

    @Bean
    public ConsumerFactory<String, byte[]> dltConsumerFactory(KafkaProperties kafkaProperties,
                                                              KafkaTopicsProperties props) {
        Map<String, Object> config = new HashMap<>();
        config.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, kafkaProperties.getBootstrapServers());
        config.put(ConsumerConfig.GROUP_ID_CONFIG, props.getGrupos().getDlt());
        config.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        config.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, ByteArrayDeserializer.class);
        config.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        config.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);
        return new DefaultKafkaConsumerFactory<>(config);
    }

    @Bean
    public ConcurrentKafkaListenerContainerFactory<String, byte[]> dltContainerFactory(
            ConsumerFactory<String, byte[]> dltConsumerFactory) {
        ConcurrentKafkaListenerContainerFactory<String, byte[]> factory =
                new ConcurrentKafkaListenerContainerFactory<>();
        factory.setConsumerFactory(dltConsumerFactory);
        factory.getContainerProperties().setAckMode(ContainerProperties.AckMode.RECORD);
        // Si el log del DLT falla no se reintenta: se registra y se continua.
        factory.setCommonErrorHandler(new DefaultErrorHandler(
                (ConsumerRecord<?, ?> record, Exception ex) ->
                        log.error("[kafka][DLT] fallo al procesar el mensaje muerto", ex),
                new FixedBackOff(0L, 0L)));
        return factory;
    }
}
