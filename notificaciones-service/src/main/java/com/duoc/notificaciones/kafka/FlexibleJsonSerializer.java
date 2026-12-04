package com.duoc.notificaciones.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.common.errors.SerializationException;
import org.apache.kafka.common.serialization.Serializer;

/**
 * Serializer del DLT: acepta tanto DTOs (los convierte a JSON) como byte[]
 * (los publica tal cual).
 *
 * El DeadLetterPublishingRecoverer recibe el valor original del ConsumerRecord.
 * Si la falla fue de negocio, el valor ya es un EventoSolicitudKafka; si la
 * falla fue de deserializacion, el valor sigue siendo byte[]. Este serializer
 * cubre ambos casos para que el mensaje muerto nunca se pierda por no poder
 * serializarlo.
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
            throw new SerializationException("no se pudo serializar el valor para el DLT", e);
        }
    }
}
