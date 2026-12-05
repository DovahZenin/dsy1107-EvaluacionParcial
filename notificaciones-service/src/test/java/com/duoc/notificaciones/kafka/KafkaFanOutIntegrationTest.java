package com.duoc.notificaciones.kafka;

import com.duoc.notificaciones.auditoria.AuditoriaService;
import com.duoc.notificaciones.notificacion.NotificacionService;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;

/**
 * Prueba de integracion con un broker Kafka embebido.
 *
 * Publica UN evento en solicitudes.eventos y comprueba el fan-out: los dos
 * consumidores del servicio (notificacion y auditoria) procesan el mismo
 * evento. Tambien protege la regresion de idempotencia por ambito: con un
 * unico conjunto compartido, el segundo consumidor descartaria el evento.
 *
 * RabbitMQ queda apagado en la prueba: aqui solo se valida Kafka.
 */
@SpringBootTest(properties = {
        "spring.kafka.bootstrap-servers=${spring.embedded.kafka.brokers}",
        "spring.kafka.consumer.auto-offset-reset=earliest",
        "spring.kafka.listener.missing-topics-fatal=false",
        "spring.rabbitmq.listener.simple.auto-startup=false",
        "spring.rabbitmq.listener.direct.auto-startup=false",
        "mensajeria.kafka.topic-eventos=test.eventos",
        "mensajeria.kafka.topic-dlt=test.eventos.DLT",
        "mensajeria.kafka.grupos.notificaciones=test-notificaciones-kafka",
        "mensajeria.kafka.grupos.auditoria=test-auditoria-kafka",
        "mensajeria.kafka.grupos.dlt=test-notificaciones-dlt"
})
@EmbeddedKafka(partitions = 3, topics = {"test.eventos", "test.eventos.DLT"})
class KafkaFanOutIntegrationTest {

    @Autowired
    private EmbeddedKafkaBroker broker;

    @MockBean
    private NotificacionService notificacionService;

    @MockBean
    private AuditoriaService auditoriaService;

    @Test
    void unEventoAlimentaNotificacionYAuditoria() throws Exception {
        String json = """
                {"eventId":"evt-fanout-1",
                 "evento":"solicitud.creada",
                 "solicitudId":42,
                 "tipo":"VACACIONES",
                 "estado":"PENDIENTE",
                 "usuarioId":"usuario-prueba",
                 "descripcion":"evento de prueba",
                 "comentarioAprobador":null,
                 "timestamp":"2026-01-01T00:00:00Z",
                 "version":1}
                """;

        Properties props = new Properties();
        props.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, broker.getBrokersAsString());
        props.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        props.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class);

        try (KafkaProducer<String, String> producer = new KafkaProducer<>(props)) {
            producer.send(new ProducerRecord<>("test.eventos", "42", json))
                    .get(10, TimeUnit.SECONDS);
        }

        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> {
            verify(notificacionService).registrarCreacion(any());
            verify(auditoriaService).registrarEvento(any());
        });
    }

    /**
     * Un DTO que pasa el constructor pero viola Bean Validation (solicitudId
     * menor que 1) es rechazado por @Valid en el listener y va directo al DLT
     * sin agotar los reintentos.
     */
    @Test
    void dtoInvalidoTerminaEnElDlt() throws Exception {
        String json = """
                {"eventId":"evt-dto-invalido-1",
                 "evento":"solicitud.creada",
                 "solicitudId":0,
                 "tipo":"VACACIONES",
                 "estado":"PENDIENTE",
                 "usuarioId":"dto-invalido-marker",
                 "descripcion":"solicitudId invalido",
                 "comentarioAprobador":null,
                 "timestamp":"2026-01-01T00:00:00Z",
                 "version":1}
                """;

        Properties props = new Properties();
        props.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, broker.getBrokersAsString());
        props.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        props.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class);

        try (KafkaProducer<String, String> producer = new KafkaProducer<>(props)) {
            producer.send(new ProducerRecord<>("test.eventos", "0", json))
                    .get(10, TimeUnit.SECONDS);
        }

        Map<String, Object> consumerProps = Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, broker.getBrokersAsString(),
                ConsumerConfig.GROUP_ID_CONFIG, "test-dlt-validacion",
                ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
                ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest",
                ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);

        try (Consumer<String, String> consumer =
                     new DefaultKafkaConsumerFactory<String, String>(consumerProps).createConsumer()) {
            consumer.subscribe(List.of("test.eventos.DLT"));

            await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> {
                ConsumerRecords<String, String> records = consumer.poll(Duration.ofSeconds(1));
                assertThat(records.records("test.eventos.DLT"))
                        .extracting(ConsumerRecord::value)
                        .anyMatch(valor -> valor.contains("dto-invalido-marker"));
            });
        }
    }

    /**
     * Un payload que no es JSON falla en el deserializador. Con
     * ErrorHandlingDeserializer el contenedor no se queda reintentando el poll:
     * el DefaultErrorHandler lo publica en el DLT y el mensaje original se
     * conserva tal cual para poder inspeccionarlo.
     */
    @Test
    void payloadInvalidoTerminaEnElDlt() throws Exception {
        Properties props = new Properties();
        props.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, broker.getBrokersAsString());
        props.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        props.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class);

        try (KafkaProducer<String, String> producer = new KafkaProducer<>(props)) {
            producer.send(new ProducerRecord<>("test.eventos", "poison", "esto-no-es-json"))
                    .get(10, TimeUnit.SECONDS);
        }

        Map<String, Object> consumerProps = Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, broker.getBrokersAsString(),
                ConsumerConfig.GROUP_ID_CONFIG, "test-dlt-verificador",
                ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
                ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest",
                ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);

        try (Consumer<String, String> consumer =
                     new DefaultKafkaConsumerFactory<String, String>(consumerProps).createConsumer()) {
            consumer.subscribe(List.of("test.eventos.DLT"));

            await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> {
                ConsumerRecords<String, String> records = consumer.poll(Duration.ofSeconds(1));
                assertThat(records.records("test.eventos.DLT"))
                        .extracting(ConsumerRecord::value)
                        .contains("esto-no-es-json");
            });
        }
    }
}
