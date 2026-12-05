package com.duoc.backend.eventos;

import org.slf4j.MDC;

/**
 * Contexto de log (MDC) para correlacionar un evento Kafka con sus logs.
 *
 * El eventId es el correlationId natural del evento: viaja en el mensaje y
 * permite seguir el mismo evento desde el productor (backend) hasta cada
 * consumidor (notificaciones, auditoria, analitica), incluso en logs de
 * servicios distintos.
 *
 * Se usa con try-with-resources para limpiar el MDC al terminar el registro y
 * no contaminar el siguiente mensaje del mismo hilo.
 */
public final class ContextoCorrelacion implements AutoCloseable {

    private static final String[] CLAVES = {
            "correlationId", "eventId", "solicitudId", "topico", "particion", "offset"
    };

    private ContextoCorrelacion() {
    }

    public static ContextoCorrelacion abrir(String correlationId,
                                            String eventId,
                                            Object solicitudId,
                                            String topico,
                                            Integer particion,
                                            Long offset) {
        limpiar();
        poner("correlationId", correlationId);
        poner("eventId", eventId);
        poner("solicitudId", solicitudId);
        poner("topico", topico);
        poner("particion", particion);
        poner("offset", offset);
        return new ContextoCorrelacion();
    }

    private static void poner(String clave, Object valor) {
        if (valor != null && !valor.toString().isBlank()) {
            MDC.put(clave, valor.toString());
        }
    }

    private static void limpiar() {
        for (String clave : CLAVES) {
            MDC.remove(clave);
        }
    }

    @Override
    public void close() {
        limpiar();
    }
}
