package com.duoc.analitica.config;

import com.duoc.analitica.kafka.EventoSolicitudKafka;
import com.duoc.analitica.kafka.ResumenAnaliticaKafka;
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
import org.springframework.kafka.support.serializer.ErrorHandlingDeserializer;
import org.springframework.kafka.support.serializer.JsonDeserializer;
import org.springframework.messaging.handler.annotation.support.MethodArgumentNotValidException;
import org.springframework.util.backoff.FixedBackOff;

import java.util.HashMap;
import java.util.Map;

/**
 * Consumidores de analitica-service y politica de errores.
 *
 * Cada topico tiene su propia ConsumerFactory porque el tipo deserializado es
 * distinto (evento de dominio vs snapshot de agregado). Se desactivan las
 * cabeceras de tipo de Spring para no confiar en lo que diga el mensaje: la
 * clase destino se fija aqui, en el codigo.
 *
 * Errores: 3 reintentos con backoff exponencial (1s, 2s, 4s) y luego al DLT.
 * Los errores de payload (IllegalArgumentException / SerializationException) no
 * se reintentan: van directo al DLT.
 */
@Configuration
public class KafkaConsumerConfig {

    private static final Logger log = LoggerFactory.getLogger(KafkaConsumerConfig.class);

    @Bean
    public DefaultErrorHandler kafkaErrorHandler(KafkaTemplate<String, Object> kafkaTemplate,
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
                SerializationException.class,
                DeserializationException.class,
                // @Valid sobre el payload: un DTO invalido va directo al DLT.
                MethodArgumentNotValidException.class,
                ConstraintViolationException.class);
        handler.setRetryListeners((record, excepcion, intento) ->
                log.warn("[kafka][analitica] fallo en intento {} de {}-{} offset {}: {}",
                        intento, record.topic(), record.partition(), record.offset(),
                        excepcion.getMessage()));
        return handler;
    }

    // ------------------------------------------------------------------
    // Consumidor del topico de eventos de dominio
    // ------------------------------------------------------------------

    @Bean
    public ConsumerFactory<String, EventoSolicitudKafka> eventosConsumerFactory(
            KafkaProperties kafkaProperties, KafkaTopicsProperties props) {
        Map<String, Object> config = new HashMap<>();
        config.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, kafkaProperties.getBootstrapServers());
        config.put(ConsumerConfig.GROUP_ID_CONFIG, props.getGrupos().getAnalitica());
        config.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        config.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);
        config.put(ConsumerConfig.MAX_POLL_RECORDS_CONFIG, 50);
        config.put(ConsumerConfig.SESSION_TIMEOUT_MS_CONFIG, 45_000);
        config.put(ConsumerConfig.HEARTBEAT_INTERVAL_MS_CONFIG, 3_000);

        JsonDeserializer<EventoSolicitudKafka> valueDeserializer =
                new JsonDeserializer<>(EventoSolicitudKafka.class, false);
        // ErrorHandlingDeserializer convierte un payload invalido en un registro
        // con header de error en vez de romper el poll: asi el DefaultErrorHandler
        // puede enviarlo al DLT (sin esto el contenedor reintenta el poll en bucle).
        return new DefaultKafkaConsumerFactory<>(
                config, new StringDeserializer(),
                new ErrorHandlingDeserializer<>(valueDeserializer));
    }

    @Bean
    public ConcurrentKafkaListenerContainerFactory<String, EventoSolicitudKafka> eventosContainerFactory(
            ConsumerFactory<String, EventoSolicitudKafka> eventosConsumerFactory,
            DefaultErrorHandler kafkaErrorHandler,
            KafkaTopicsProperties props) {
        ConcurrentKafkaListenerContainerFactory<String, EventoSolicitudKafka> factory =
                new ConcurrentKafkaListenerContainerFactory<>();
        factory.setConsumerFactory(eventosConsumerFactory);
        factory.setCommonErrorHandler(kafkaErrorHandler);
        factory.setConcurrency(props.getConcurrencia());
        factory.getContainerProperties().setAckMode(ContainerProperties.AckMode.RECORD);
        return factory;
    }

    // ------------------------------------------------------------------
    // Consumidor del topico de agregados (topico compactado)
    // ------------------------------------------------------------------

    @Bean
    public ConsumerFactory<String, ResumenAnaliticaKafka> resumenConsumerFactory(
            KafkaProperties kafkaProperties, KafkaTopicsProperties props) {
        Map<String, Object> config = new HashMap<>();
        config.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, kafkaProperties.getBootstrapServers());
        config.put(ConsumerConfig.GROUP_ID_CONFIG, props.getGrupos().getResumen());
        config.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        config.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);

        JsonDeserializer<ResumenAnaliticaKafka> valueDeserializer =
                new JsonDeserializer<>(ResumenAnaliticaKafka.class, false);
        return new DefaultKafkaConsumerFactory<>(
                config, new StringDeserializer(),
                new ErrorHandlingDeserializer<>(valueDeserializer));
    }

    @Bean
    public ConcurrentKafkaListenerContainerFactory<String, ResumenAnaliticaKafka> resumenContainerFactory(
            ConsumerFactory<String, ResumenAnaliticaKafka> resumenConsumerFactory,
            DefaultErrorHandler kafkaErrorHandler) {
        ConcurrentKafkaListenerContainerFactory<String, ResumenAnaliticaKafka> factory =
                new ConcurrentKafkaListenerContainerFactory<>();
        factory.setConsumerFactory(resumenConsumerFactory);
        factory.setCommonErrorHandler(kafkaErrorHandler);
        factory.getContainerProperties().setAckMode(ContainerProperties.AckMode.RECORD);
        return factory;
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
        config.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        config.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);
        return new DefaultKafkaConsumerFactory<>(
                config, new StringDeserializer(), new ByteArrayDeserializer());
    }

    @Bean
    public ConcurrentKafkaListenerContainerFactory<String, byte[]> dltContainerFactory(
            ConsumerFactory<String, byte[]> dltConsumerFactory) {
        ConcurrentKafkaListenerContainerFactory<String, byte[]> factory =
                new ConcurrentKafkaListenerContainerFactory<>();
        factory.setConsumerFactory(dltConsumerFactory);
        factory.getContainerProperties().setAckMode(ContainerProperties.AckMode.RECORD);
        factory.setCommonErrorHandler(new DefaultErrorHandler(
                (ConsumerRecord<?, ?> record, Exception ex) ->
                        log.error("[kafka][analitica][DLT] fallo al procesar el mensaje muerto", ex),
                new FixedBackOff(0L, 0L)));
        return factory;
    }
}
