package com.duoc.adminkafka.web.dto;

import java.util.List;
import java.util.Map;

/** Vista de un topico: particiones, replicas y configuraciones no-default. */
public record TopicoView(
        String nombre,
        int particiones,
        int replicas,
        boolean interno,
        Map<String, String> configuraciones,
        List<ParticionView> detalleParticiones) {

    public record ParticionView(int id, int lider, List<Integer> replicas, List<Integer> isr) {
    }
}
