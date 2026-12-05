package com.duoc.backend.config;

import com.duoc.backend.eventos.EventoSolicitudKafka;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.boot.autoconfigure.kafka.KafkaProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.kafka.support.serializer.JsonSerializer;

import java.util.HashMap;
import java.util.Map;

/**
 * Configuracion Kafka del backend: SOLO publicacion.
 *
 * El backend es el productor del topico de eventos de dominio. La configuracion
 * es deliberadamente tolerante a fallos: si no hay brokers (por ejemplo en ECS,
 * donde Kafka no esta desplegado) el envio queda en un warning y la operacion
 * de negocio NO se rompe, igual que con RabbitMQ.
 *
 * Los topicos se declaran ademas como beans NewTopic: al conectar, KafkaAdmin
 * los crea con las particiones, replicas y politicas de retencion del bloque
 * mensajeria.kafka. Si ya existen con la misma configuracion, no hace nada.
 */
@Configuration
@EnableConfigurationProperties(KafkaTopicsProperties.class)
public class KafkaPublicacionConfig {

    /** Tiempo maximo que un send() puede esperar metadata antes de degradar. */
    private static final int MAX_BLOCK_MS = 3_000;

    @Bean
    public ProducerFactory<String, EventoSolicitudKafka> productorKafka(KafkaProperties kafkaProperties) {
        Map<String, Object> props = new HashMap<>();
        props.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, kafkaProperties.getBootstrapServers());
        props.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        props.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, JsonSerializer.class);
        // Durabilidad: acks=all + idempotencia = sin duplicados ni perdida por lider.
        props.put(ProducerConfig.ACKS_CONFIG, "all");
        props.put(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, true);
        props.put(ProducerConfig.RETRIES_CONFIG, 3);
        // Sin brokers, send() no debe bloquear el request HTTP del usuario.
        props.put(ProducerConfig.MAX_BLOCK_MS_CONFIG, MAX_BLOCK_MS);
        // delivery.timeout.ms debe ser >= linger.ms + request.timeout.ms.
        props.put(ProducerConfig.REQUEST_TIMEOUT_MS_CONFIG, 5_000);
        props.put(ProducerConfig.DELIVERY_TIMEOUT_MS_CONFIG, 10_000);
        props.put(ProducerConfig.COMPRESSION_TYPE_CONFIG, "snappy");
        props.put(ProducerConfig.LINGER_MS_CONFIG, 5);
        // Batch de 16 KB: agrupa eventos y reduce round-trips al broker.
        props.put(ProducerConfig.BATCH_SIZE_CONFIG, 16_384);
        props.put(JsonSerializer.ADD_TYPE_INFO_HEADERS, false);
        return new DefaultKafkaProducerFactory<>(props);
    }

    @Bean
    public KafkaTemplate<String, EventoSolicitudKafka> kafkaTemplate(
            ProducerFactory<String, EventoSolicitudKafka> productor) {
        return new KafkaTemplate<>(productor);
    }

    /**
     * Declara la topologia al arrancar. fatalIfBrokerNotAvailable=false permite
     * que el backend arranque en ECS (sin Kafka) sin caerse.
     */
    @Bean
    public KafkaAdmin kafkaAdmin(KafkaProperties kafkaProperties) {
        KafkaAdmin admin = new KafkaAdmin(Map.of(
                ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, kafkaProperties.getBootstrapServers()));
        admin.setFatalIfBrokerNotAvailable(false);
        admin.setOperationTimeout(5);
        return admin;
    }

    @Bean
    public NewTopic topicoEventos(KafkaTopicsProperties props) {
        return TopicBuilder.name(props.getTopicEventos())
                .partitions(props.getParticiones())
                .replicas(props.getReplicas())
                .configs(props.configuracionEventos())
                .build();
    }

    @Bean
    public NewTopic topicoAnalitica(KafkaTopicsProperties props) {
        return TopicBuilder.name(props.getTopicAnalitica())
                .partitions(props.getParticiones())
                .replicas(props.getReplicas())
                .configs(props.configuracionAnalitica())
                .build();
    }

    @Bean
    public NewTopic topicoDlt(KafkaTopicsProperties props) {
        // Una sola particion: el DLT es para inspeccion, no para throughput.
        return TopicBuilder.name(props.getTopicDlt())
                .partitions(1)
                .replicas(props.getReplicas())
                .configs(props.configuracionDlt())
                .build();
    }
}
