package com.duoc.analitica.config;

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

import java.util.HashMap;
import java.util.Map;

/**
 * Topologia y productor de analitica-service.
 *
 * El servicio consume "solicitudes.eventos" y publica snapshots del agregado en
 * "solicitudes.analitica". Los topicos se declaran como beans NewTopic, igual
 * que en backend y notificaciones-service: la topologia queda en el codigo y no
 * depende de que alguien cree los topicos a mano con un script.
 */
@Configuration
@EnableConfigurationProperties(KafkaTopicsProperties.class)
public class KafkaTopicsConfig {

    @Bean
    public ProducerFactory<String, Object> productorKafka(KafkaProperties kafkaProperties) {
        Map<String, Object> props = new HashMap<>();
        props.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, kafkaProperties.getBootstrapServers());
        props.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        // FlexibleJsonSerializer acepta EventoSolicitudKafka, ResumenAnaliticaKafka y byte[].
        props.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG,
                com.duoc.analitica.kafka.FlexibleJsonSerializer.class.getName());
        props.put(ProducerConfig.ACKS_CONFIG, "all");
        props.put(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, true);
        props.put(ProducerConfig.RETRIES_CONFIG, 3);
        props.put(ProducerConfig.MAX_BLOCK_MS_CONFIG, 3_000);
        // delivery.timeout.ms debe ser >= linger.ms + request.timeout.ms.
        props.put(ProducerConfig.REQUEST_TIMEOUT_MS_CONFIG, 5_000);
        props.put(ProducerConfig.DELIVERY_TIMEOUT_MS_CONFIG, 10_000);
        props.put(ProducerConfig.COMPRESSION_TYPE_CONFIG, "snappy");
        props.put(ProducerConfig.LINGER_MS_CONFIG, 5);
        // Batch de 16 KB: agrupa eventos y reduce round-trips al broker.
        props.put(ProducerConfig.BATCH_SIZE_CONFIG, 16_384);
        return new DefaultKafkaProducerFactory<>(props);
    }

    @Bean
    public KafkaTemplate<String, Object> kafkaTemplate(ProducerFactory<String, Object> productor) {
        return new KafkaTemplate<>(productor);
    }

    @Bean
    public KafkaAdmin kafkaAdmin(KafkaProperties kafkaProperties) {
        KafkaAdmin admin = new KafkaAdmin(Map.of(
                ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, kafkaProperties.getBootstrapServers()));
        // En ECS / CI no hay brokers: el servicio debe arrancar igual.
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
        return TopicBuilder.name(props.getTopicDlt())
                .partitions(1)
                .replicas(props.getReplicas())
                .configs(props.configuracionDlt())
                .build();
    }
}
