package com.duoc.analitica.web.dto;

import com.duoc.analitica.kafka.ResumenAnaliticaKafka;

import java.util.List;
import java.util.Map;

/**
 * Respuesta de GET /api/analitica/resumen.
 *
 * Incluye dos vistas del mismo estado:
 *  - el agregado calculado en caliente por este servicio (total* y por*);
 *  - el ultimo snapshot leido del topico compactado (ultimoResumen), que
 *    demuestra que el mensaje viajo por Kafka y volvio a entrar.
 */
public record ResumenView(
        long totalEventos,
        long creadas,
        long evaluadas,
        long eliminadas,
        Map<String, Long> porTipo,
        Map<String, Long> porEstado,
        String ultimaActualizacion,
        ResumenAnaliticaKafka ultimoResumen,
        List<EventoRecienteView> eventosRecientes) {
}
