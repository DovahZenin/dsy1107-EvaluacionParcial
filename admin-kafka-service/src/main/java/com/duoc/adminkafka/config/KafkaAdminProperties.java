package com.duoc.adminkafka.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Valores por defecto y nombres de la topologia del sistema.
 *
 * La API de administracion permite crear topicos con valores explicitos, pero
 * si el cliente no los envia se usan estos (los mismos 3 topicos de la EP).
 */
@ConfigurationProperties(prefix = "mensajeria.kafka")
public class KafkaAdminProperties {

    private String topicEventos = "solicitudes.eventos";
    private String topicAnalitica = "solicitudes.analitica";
    private String topicDlt = "solicitudes.eventos.DLT";

    private int particiones = 3;
    private short replicas = 2;
    private int minInsyncReplicas = 1;
    private long retencionEventosMs = 604_800_000L;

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
}
