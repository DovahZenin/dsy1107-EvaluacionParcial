package com.duoc.notificaciones.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.boot.autoconfigure.kafka.KafkaProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaAdmin;

import java.util.Map;

/**
 * Declaracion de la topologia Kafka desde el consumidor.
 *
 * RabbitMQ tiene RabbitTopologyConfig; Kafka tiene este equivalente. Al
 * arrancar, KafkaAdmin crea los topicos con particiones, replicas, retencion y
 * cleanup policy del bloque mensajeria.kafka. Es idempotente: si ya existen con
 * la misma configuracion no hace nada.
 */
@Configuration
@EnableConfigurationProperties(KafkaTopicsProperties.class)
public class KafkaTopicsConfig {

    @Bean
    public KafkaAdmin kafkaAdmin(KafkaProperties kafkaProperties) {
        KafkaAdmin admin = new KafkaAdmin(Map.of(
                "bootstrap.servers", kafkaProperties.getBootstrapServers()));
        // En ECS no hay Kafka: el servicio debe arrancar igual.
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
