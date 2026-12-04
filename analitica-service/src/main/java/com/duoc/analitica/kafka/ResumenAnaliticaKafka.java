package com.duoc.analitica.kafka;

import java.util.Map;

/**
 * Agregado que analitica-service publica en "solicitudes.analitica".
 *
 * El topico esta configurado con cleanup.policy=compact,delete: la clave del
 * mensaje identifica el agregado (por ahora "global") y Kafka conserva solo el
 * ultimo valor. Asi un consumidor que se conecte tarde lee el estado actual sin
 * reprocesar toda la historia.
 *
 * Es un snapshot completo (no un delta): reconstruir el estado es simplemente
 * quedarse con el ultimo mensaje de cada clave.
 */
public record ResumenAnaliticaKafka(
        String eventId,
        long totalEventos,
        long creadas,
        long evaluadas,
        long eliminadas,
        Map<String, Long> porTipo,
        Map<String, Long> porEstado,
        String ultimoEvento,
        Long ultimaSolicitudId,
        String timestamp) {
}
