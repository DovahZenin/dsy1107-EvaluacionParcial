package com.duoc.notificaciones.kafka;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * El fan-out exige que el mismo eventId sea "nuevo" una vez por ambito:
 * notificacion y auditoria deben procesar ambos el mismo evento.
 */
class IdempotenciaKafkaTest {

    @Test
    void elMismoEventoEsNuevoUnaVezPorAmbito() {
        IdempotenciaKafka idempotencia = new IdempotenciaKafka();

        assertThat(idempotencia.primeraVez("notificacion", "evt-1")).isTrue();
        assertThat(idempotencia.primeraVez("auditoria", "evt-1")).isTrue();

        assertThat(idempotencia.primeraVez("notificacion", "evt-1")).isFalse();
        assertThat(idempotencia.primeraVez("auditoria", "evt-1")).isFalse();
    }

    @Test
    void sinEventIdSeProcesaParaNoPerderMensajes() {
        IdempotenciaKafka idempotencia = new IdempotenciaKafka();
        assertThat(idempotencia.primeraVez("notificacion", null)).isTrue();
        assertThat(idempotencia.primeraVez("notificacion", " ")).isTrue();
    }
}
