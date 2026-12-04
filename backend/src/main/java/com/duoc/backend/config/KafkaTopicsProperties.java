package com.duoc.backend.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Topologia Kafka del sistema, leida del bloque "mensajeria.kafka".
 *
 * Igual que con RabbitMQ, ningun nombre de topico vive en el codigo Java: los
 * productores y los beans NewTopic leen de aqui. Los valores por defecto
 * coinciden con los de notificaciones-service, analitica-service y
 * admin-kafka-service.
 */
@ConfigurationProperties(prefix = "mensajeria.kafka")
public class KafkaTopicsProperties {

    private String topicEventos = "solicitudes.eventos";
    private String topicAnalitica = "solicitudes.analitica";
    private String topicDlt = "solicitudes.eventos.DLT";

    private int particiones = 3;
    private short replicas = 2;
    private int minInsyncReplicas = 1;

    private long retencionEventosMs = 604_800_000L;      // 7 dias
    private long retencionAnaliticaMs = 2_592_000_000L;  // 30 dias
    private long retencionDltMs = 1_209_600_000L;        // 14 dias

    /** Configuracion del topico de eventos de dominio (flujo principal). */
    public Map<String, String> configuracionEventos() {
        Map<String, String> config = new LinkedHashMap<>();
        config.put("cleanup.policy", "delete");
        config.put("retention.ms", String.valueOf(retencionEventosMs));
        config.put("min.insync.replicas", String.valueOf(minInsyncReplicas));
        config.put("max.message.bytes", "1048588");
        config.put("compression.type", "producer");
        return config;
    }

    /** Topico de agregados: compactado, conserva el ultimo valor por clave. */
    public Map<String, String> configuracionAnalitica() {
        Map<String, String> config = new LinkedHashMap<>();
        config.put("cleanup.policy", "compact,delete");
        config.put("retention.ms", String.valueOf(retencionAnaliticaMs));
        config.put("min.insync.replicas", String.valueOf(minInsyncReplicas));
        config.put("segment.ms", "3600000");
        return config;
    }

    /** Topico de mensajes no entregados: retencion corta y explicita. */
    public Map<String, String> configuracionDlt() {
        Map<String, String> config = new LinkedHashMap<>();
        config.put("cleanup.policy", "delete");
        config.put("retention.ms", String.valueOf(retencionDltMs));
        config.put("min.insync.replicas", String.valueOf(minInsyncReplicas));
        return config;
    }

    public String getTopicEventos() {
        return topicEventos;
    }

    public void setTopicEventos(String topicEventos) {
        this.topicEventos = topicEventos;
    }

    public String getTopicAnalitica() {
        return topicAnalitica;
    }

    public void setTopicAnalitica(String topicAnalitica) {
        this.topicAnalitica = topicAnalitica;
    }

    public String getTopicDlt() {
        return topicDlt;
    }

    public void setTopicDlt(String topicDlt) {
        this.topicDlt = topicDlt;
    }

    public int getParticiones() {
        return particiones;
    }

    public void setParticiones(int particiones) {
        this.particiones = particiones;
    }

    public short getReplicas() {
        return replicas;
    }

    public void setReplicas(short replicas) {
        this.replicas = replicas;
    }

    public int getMinInsyncReplicas() {
        return minInsyncReplicas;
    }

    public void setMinInsyncReplicas(int minInsyncReplicas) {
        this.minInsyncReplicas = minInsyncReplicas;
    }

    public long getRetencionEventosMs() {
        return retencionEventosMs;
    }

    public void setRetencionEventosMs(long retencionEventosMs) {
        this.retencionEventosMs = retencionEventosMs;
    }

    public long getRetencionAnaliticaMs() {
        return retencionAnaliticaMs;
    }

    public void setRetencionAnaliticaMs(long retencionAnaliticaMs) {
        this.retencionAnaliticaMs = retencionAnaliticaMs;
    }

    public long getRetencionDltMs() {
        return retencionDltMs;
    }

    public void setRetencionDltMs(long retencionDltMs) {
        this.retencionDltMs = retencionDltMs;
    }
}
