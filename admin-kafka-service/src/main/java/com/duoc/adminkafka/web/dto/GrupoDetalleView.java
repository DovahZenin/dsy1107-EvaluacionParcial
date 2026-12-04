package com.duoc.adminkafka.web.dto;

import java.util.List;

/**
 * Detalle de un consumer group con lag por particion.
 *
 * lag = ultimo offset del topico - offset confirmado por el grupo. Si es 0, el
 * grupo esta al dia. Es el indicador que se muestra en kafka-ui y el que usa la
 * rubrica para verificar el balanceo entre consumidores.
 */
public record GrupoDetalleView(
        String grupo,
        String estado,
        String coordinador,
        int miembros,
        List<MiembroView> detalleMiembros,
        List<ParticionLagView> particiones,
        long lagTotal) {

    public record MiembroView(
            String id,
            String clientId,
            String host,
            List<String> asignaciones) {
    }

    public record ParticionLagView(
            String topico,
            int particion,
            Long offsetConsumido,
            Long offsetFinal,
            Long lag) {
    }
}
