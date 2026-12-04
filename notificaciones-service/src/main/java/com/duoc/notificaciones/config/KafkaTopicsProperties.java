package com.duoc.notificaciones.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Topologia Kafka del sistema (mismos nombres que backend y analitica-service).
 *
 * Incluye los consumer groups: cada dominio funcional tiene el suyo para que
 * Rabbit y Kafka sigan el mismo principio de separacion de responsabilidades.
 */
@ConfigurationProperties(prefix = "mensajeria.kafka")
public class KafkaTopicsProperties {

    private String topicEventos = "solicitudes.eventos";
    private String topicAnalitica = "solicitudes.analitica";
    private String topicDlt = "solicitudes.eventos.DLT";

    private int particiones = 3;
    private short replicas = 2;
    private int minInsyncReplicas = 1;
    private int concurrencia = 3;

    private long retencionEventosMs = 604_800_000L;
    private long retencionAnaliticaMs = 2_592_000_000L;
    private long retencionDltMs = 1_209_600_000L;

    private Grupos grupos = new Grupos();

    public static class Grupos {
        private String notificaciones = "notificaciones-kafka";
        private String auditoria = "auditoria-kafka";
        private String analitica = "analitica-kafka";
        private String resumen = "analitica-resumen-kafka";
        private String dlt = "notificaciones-dlt";

        public String getNotificaciones() {
            return notificaciones;
        }

        public void setNotificaciones(String notificaciones) {
            this.notificaciones = notificaciones;
        }

        public String getAuditoria() {
            return auditoria;
        }

        public void setAuditoria(String auditoria) {
            this.auditoria = auditoria;
        }

        public String getAnalitica() {
            return analitica;
        }

        public void setAnalitica(String analitica) {
            this.analitica = analitica;
        }

        public String getResumen() {
            return resumen;
        }

        public void setResumen(String resumen) {
            this.resumen = resumen;
        }

        public String getDlt() {
            return dlt;
        }

        public void setDlt(String dlt) {
            this.dlt = dlt;
        }
    }

    public Map<String, String> configuracionEventos() {
        Map<String, String> config = new LinkedHashMap<>();
        config.put("cleanup.policy", "delete");
        config.put("retention.ms", String.valueOf(retencionEventosMs));
        config.put("min.insync.replicas", String.valueOf(minInsyncReplicas));
        config.put("max.message.bytes", "1048588");
        config.put("compression.type", "producer");
        return config;
    }

    public Map<String, String> configuracionAnalitica() {
        Map<String, String> config = new LinkedHashMap<>();
        config.put("cleanup.policy", "compact,delete");
        config.put("retention.ms", String.valueOf(retencionAnaliticaMs));
        config.put("min.insync.replicas", String.valueOf(minInsyncReplicas));
        config.put("segment.ms", "3600000");
        return config;
    }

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

    public int getConcurrencia() {
        return concurrencia;
    }

    public void setConcurrencia(int concurrencia) {
        this.concurrencia = concurrencia;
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

    public Grupos getGrupos() {
        return grupos;
    }

    public void setGrupos(Grupos grupos) {
        this.grupos = grupos;
    }
}
