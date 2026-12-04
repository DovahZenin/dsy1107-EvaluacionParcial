package com.duoc.analitica.kafka;

import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Deduplicacion por eventId para la entrega at-least-once de Kafka.
 *
 * Limitacion documentada: el registro es en memoria. Un reinicio del servicio
 * puede reprocesar eventos antiguos (el consumidor arranca en earliest); por eso
 * el agregado se publica como snapshot idempotente y no como delta acumulativo.
 */
@Component
public class IdempotenciaKafka {

    private static final int LIMITE = 20_000;

    private final Set<String> procesados = ConcurrentHashMap.newKeySet();

    public boolean primeraVez(String eventId) {
        if (eventId == null || eventId.isBlank()) {
            return true;
        }
        boolean nueva = procesados.add(eventId);
        if (procesados.size() > LIMITE) {
            procesados.clear();
        }
        return nueva;
    }
}
