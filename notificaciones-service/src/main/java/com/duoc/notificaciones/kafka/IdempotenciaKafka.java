package com.duoc.notificaciones.kafka;

import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Deduplicacion basica por (ambito, eventId).
 *
 * Kafka entrega al menos una vez: si el consumidor cae entre procesar y
 * commitear el offset, el mensaje se reentrega. Con este registro el efecto de
 * negocio se aplica una sola vez.
 *
 * El ambito es imprescindible cuando varios consumidores (fan-out) leen el
 * mismo topico: notificacion y auditoria deben procesar el MISMO eventId, por
 * lo que cada dominio lleva su propio conjunto. Sin ambito, el segundo
 * consumidor veria el evento como duplicado y lo descartaria.
 *
 * Limitacion conocida (documentada en docs/kafka.md): el registro vive en
 * memoria. En produccion se respaldaria en una tabla con clave unica
 * (ambito, eventId) o en Redis.
 */
@Component
public class IdempotenciaKafka {

    private static final int LIMITE = 10_000;

    private final Set<String> procesados = ConcurrentHashMap.newKeySet();

    /** true si el evento no se habia procesado antes en este ambito. */
    public boolean primeraVez(String ambito, String eventId) {
        if (eventId == null || eventId.isBlank()) {
            return true;
        }
        String clave = (ambito == null || ambito.isBlank() ? "default" : ambito) + ":" + eventId;
        boolean nueva = procesados.add(clave);
        if (procesados.size() > LIMITE) {
            // Cota de memoria para la demo; un registro persistente no necesita esto.
            procesados.clear();
        }
        return nueva;
    }

    /** Compatibilidad: sin ambito explicito se usa el conjunto "default". */
    public boolean primeraVez(String eventId) {
        return primeraVez("default", eventId);
    }
}
