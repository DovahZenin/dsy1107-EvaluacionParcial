package com.duoc.adminkafka.web.dto;

import java.util.List;
import java.util.Set;

/** Fila del listado de consumer groups. */
public record GrupoView(
        String grupo,
        String estado,
        int miembros,
        Set<String> topicos,
        long lagTotal,
        boolean simpleConsumerGroup) {
}
