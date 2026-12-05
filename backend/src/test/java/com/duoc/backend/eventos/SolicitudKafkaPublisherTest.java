package com.duoc.backend.eventos;

import com.duoc.backend.config.KafkaTopicsProperties;
import com.duoc.backend.model.Solicitud;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.apache.kafka.common.KafkaException;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SolicitudKafkaPublisherTest {

    @SuppressWarnings("unchecked")
    private final KafkaTemplate<String, EventoSolicitudKafka> template = mock(KafkaTemplate.class);

    private final KafkaTopicsProperties props = new KafkaTopicsProperties();

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void publicarCreadaEnviaEventoConLaSolicitudComoClave() {
        CompletableFuture<SendResult<String, EventoSolicitudKafka>> futuro = new CompletableFuture<>();
        futuro.complete(null);
        when(template.send(anyString(), anyString(), any())).thenReturn(futuro);

        Solicitud solicitud = new Solicitud();
        solicitud.setId(42L);
        solicitud.setUsuarioId("usuario-1");
        solicitud.setTipo(Solicitud.TipoSolicitud.VACACIONES);

        new SolicitudKafkaPublisher(template, props, validator).publicarCreada(solicitud);

        ArgumentCaptor<EventoSolicitudKafka> captor = ArgumentCaptor.forClass(EventoSolicitudKafka.class);
        verify(template).send(eq("solicitudes.eventos"), eq("42"), captor.capture());

        EventoSolicitudKafka evento = captor.getValue();
        assertEquals("solicitud.creada", evento.evento());
        assertEquals(42L, evento.solicitudId());
        assertEquals("usuario-1", evento.usuarioId());
        assertNotNull(evento.eventId());
        assertEquals(EventoSolicitudKafka.VERSION_ACTUAL, evento.version());
    }

    @Test
    void publicarSinBrokerNoRompeLaOperacionDeNegocio() {
        when(template.send(anyString(), anyString(), any()))
                .thenThrow(new KafkaException("sin brokers disponibles"));

        Solicitud solicitud = new Solicitud();
        solicitud.setId(7L);

        SolicitudKafkaPublisher publisher = new SolicitudKafkaPublisher(template, props, validator);

        assertDoesNotThrow(() -> publisher.publicarCreada(solicitud));
    }
}
