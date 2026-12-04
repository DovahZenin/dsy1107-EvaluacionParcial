package com.duoc.analitica.web.dto;

/**
 * Un evento ya procesado, para mostrarlo en la vista de streaming del frontend.
 */
public record EventoRecienteView(
        String evento,
        Long solicitudId,
        String tipo,
        String estado,
        String usuarioId,
        String timestamp) {
}
