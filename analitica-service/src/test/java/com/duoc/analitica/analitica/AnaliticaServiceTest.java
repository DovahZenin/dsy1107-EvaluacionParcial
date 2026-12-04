package com.duoc.analitica.analitica;

import com.duoc.analitica.config.KafkaTopicsProperties;
import com.duoc.analitica.kafka.EventoSolicitudKafka;
import com.duoc.analitica.kafka.IdempotenciaKafka;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.core.KafkaTemplate;

import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Pruebas de la agregacion de analitica: conteos por evento/tipo/estado,
 * idempotencia por eventId y publicacion del snapshot en el topico compactado.
 */
class AnaliticaServiceTest {

    private ResumenAnalitica resumen;
    private IdempotenciaKafka idempotencia;
    private KafkaTemplate<String, Object> kafkaTemplate;
    private KafkaTopicsProperties props;
    private AnaliticaService service;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void preparar() {
        resumen = new ResumenAnalitica();
        idempotencia = new IdempotenciaKafka();
        kafkaTemplate = mock(KafkaTemplate.class);
        props = new KafkaTopicsProperties();
        props.setTopicEventos("solicitudes.eventos");
        props.setTopicAnalitica("solicitudes.analitica");

        // El envio no completa: el callback whenComplete no se ejecuta y la
        // prueba se concentra en la agregacion, no en la red de Kafka.
        when(kafkaTemplate.send(anyString(), anyString(), any()))
                .thenReturn(new CompletableFuture<>());

        service = new AnaliticaService(resumen, idempotencia, kafkaTemplate, props);
    }

    @Test
    void agregaEventosPorTipoYEstado() {
        service.procesar(evento("e1", "solicitud.creada", 1L, "VACACIONES", "PENDIENTE"));
        service.procesar(evento("e2", "solicitud.evaluada", 1L, "VACACIONES", "APROBADA"));
        service.procesar(evento("e3", "solicitud.eliminada", 2L, "LICENCIA_MEDICA", "APROBADA"));

        var vista = resumen.vista();
        assertThat(vista.totalEventos()).isEqualTo(3);
        assertThat(vista.creadas()).isEqualTo(1);
        assertThat(vista.evaluadas()).isEqualTo(1);
        assertThat(vista.eliminadas()).isEqualTo(1);
        assertThat(vista.porTipo()).containsEntry("VACACIONES", 2L)
                .containsEntry("LICENCIA_MEDICA", 1L);
        assertThat(vista.porEstado()).containsEntry("APROBADA", 2L)
                .containsEntry("PENDIENTE", 1L);
        assertThat(vista.eventosRecientes()).hasSize(3);
    }

    @Test
    void ignoraEventosDuplicadosPorEventId() {
        EventoSolicitudKafka evento =
                evento("mismo-id", "solicitud.creada", 1L, "VACACIONES", "PENDIENTE");

        assertThat(service.procesar(evento)).isTrue();
        assertThat(service.procesar(evento)).isFalse();

        assertThat(resumen.vista().totalEventos()).isEqualTo(1);
        // Solo un snapshot publicado: el duplicado no vuelve a publicar.
        verify(kafkaTemplate, times(1))
                .send(eq("solicitudes.analitica"), eq(AnaliticaService.CLAVE_AGREGADO), any());
    }

    @Test
    void rechazaTipoInvalidoAlSimular() {
        assertThatThrownBy(() -> service.simular("NO_EXISTE", "u1", "d"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("tipo invalido");
    }

    private EventoSolicitudKafka evento(String eventId, String nombre, Long solicitudId,
                                        String tipo, String estado) {
        return new EventoSolicitudKafka(
                eventId, nombre, solicitudId, tipo, estado, "usuario",
                "descripcion", null, "2026-01-01T00:00:00Z",
                EventoSolicitudKafka.VERSION_ACTUAL);
    }
}
