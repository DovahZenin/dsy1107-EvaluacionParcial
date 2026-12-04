package com.duoc.analitica.analitica;

import com.duoc.analitica.config.KafkaTopicsProperties;
import com.duoc.analitica.kafka.EventoSolicitudKafka;
import com.duoc.analitica.kafka.IdempotenciaKafka;
import com.duoc.analitica.kafka.ResumenAnaliticaKafka;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

/**
 * Logica de analitica: agrega eventos y publica el snapshot en el topico
 * compactado "solicitudes.analitica".
 *
 * El snapshot se envia con clave "global": el topico tiene cleanup.policy
 * compact,delete, por lo que Kafka conserva el ultimo resumen por clave y un
 * consumidor nuevo puede reconstruir el estado leyendo solo el final del log.
 */
@Service
public class AnaliticaService {

    private static final Logger log = LoggerFactory.getLogger(AnaliticaService.class);

    private static final Set<String> TIPOS_VALIDOS = Set.of(
            "VACACIONES", "PERMISO_ADMINISTRATIVO", "LICENCIA_MEDICA", "TRABAJO_REMOTO");

    public static final String CLAVE_AGREGADO = "global";

    private final ResumenAnalitica resumen;
    private final IdempotenciaKafka idempotencia;
    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final KafkaTopicsProperties props;

    public AnaliticaService(ResumenAnalitica resumen,
                            IdempotenciaKafka idempotencia,
                            KafkaTemplate<String, Object> kafkaTemplate,
                            KafkaTopicsProperties props) {
        this.resumen = resumen;
        this.idempotencia = idempotencia;
        this.kafkaTemplate = kafkaTemplate;
        this.props = props;
    }

    /**
     * Procesa un evento del topico de dominio.
     *
     * @return true si se proceso; false si era un duplicado.
     */
    public boolean procesar(EventoSolicitudKafka evento) {
        if (!idempotencia.primeraVez(evento.eventId())) {
            log.debug("[analitica] evento duplicado {} ignorado", evento.eventId());
            return false;
        }

        ResumenAnaliticaKafka snapshot = resumen.registrar(evento);
        log.info("[analitica] {} solicitud #{} agregada: total={} creadas={} evaluadas={} eliminadas={}",
                evento.evento(), evento.solicitudId(),
                snapshot.totalEventos(), snapshot.creadas(),
                snapshot.evaluadas(), snapshot.eliminadas());

        publicarResumen(snapshot);
        return true;
    }

    /**
     * Publica un evento de ejemplo en el topico de dominio. Sirve para probar
     * el flujo completo sin depender del backend ni de RabbitMQ.
     */
    public EventoSolicitudKafka simular(String tipo, String usuarioId, String descripcion) {
        String tipoNormalizado = tipo == null ? "" : tipo.trim().toUpperCase();
        if (!TIPOS_VALIDOS.contains(tipoNormalizado)) {
            throw new IllegalArgumentException(
                    "tipo invalido: use uno de " + TIPOS_VALIDOS);
        }
        String usuario = (usuarioId == null || usuarioId.isBlank()) ? "usuario-demo" : usuarioId.trim();
        String texto = (descripcion == null || descripcion.isBlank())
                ? "evento simulado desde analitica-service"
                : descripcion.trim();

        EventoSolicitudKafka evento = new EventoSolicitudKafka(
                UUID.randomUUID().toString(),
                "solicitud.creada",
                System.currentTimeMillis(),
                tipoNormalizado,
                "PENDIENTE",
                usuario,
                texto,
                null,
                Instant.now().toString(),
                EventoSolicitudKafka.VERSION_ACTUAL);

        kafkaTemplate.send(props.getTopicEventos(), String.valueOf(evento.solicitudId()), evento)
                .whenComplete((resultado, error) -> {
                    if (error != null) {
                        log.warn("[analitica] no se pudo publicar el evento simulado: {}",
                                error.getMessage());
                        return;
                    }
                    if (resultado != null) {
                        log.info("[analitica] evento simulado publicado (particion={}, offset={})",
                                resultado.getRecordMetadata().partition(),
                                resultado.getRecordMetadata().offset());
                    }
                });
        return evento;
    }

    private void publicarResumen(ResumenAnaliticaKafka snapshot) {
        try {
            kafkaTemplate.send(props.getTopicAnalitica(), CLAVE_AGREGADO, snapshot)
                    .whenComplete((resultado, error) -> {
                        if (error != null) {
                            log.warn("[analitica] no se pudo publicar el resumen: {}",
                                    error.getMessage());
                            return;
                        }
                        if (resultado != null) {
                            log.info("[analitica] resumen publicado (particion={}, offset={})",
                                    resultado.getRecordMetadata().partition(),
                                    resultado.getRecordMetadata().offset());
                        }
                    });
        } catch (RuntimeException e) {
            // Nunca dejamos que un fallo al publicar el agregado tumbe el listener.
            log.warn("[analitica] envio de resumen descartado: {}", e.getMessage());
        }
    }
}
