package com.duoc.analitica.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.common.errors.SerializationException;
import org.apache.kafka.common.serialization.Serializer;

/**
 * Serializer del productor de analitica y del DLT: acepta DTOs (los convierte
 * a JSON) y byte[] (los publica tal cual). Es el mismo patron que usa
 * notificaciones-service para que un mensaje muerto nunca falle al publicarse.
 */
public class FlexibleJsonSerializer implements Serializer<Object> {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Override
    public byte[] serialize(String topic, Object data) {
        if (data == null) {
            return null;
        }
        if (data instanceof byte[] bytes) {
            return bytes;
        }
        try {
            return MAPPER.writeValueAsBytes(data);
        } catch (Exception e) {
            throw new SerializationException("no se pudo serializar el valor para Kafka", e);
        }
    }
}
