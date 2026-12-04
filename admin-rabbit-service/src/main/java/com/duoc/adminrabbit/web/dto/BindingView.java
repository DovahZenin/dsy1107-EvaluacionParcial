package com.duoc.adminrabbit.web.dto;

/**
 * Binding exchange -> cola tal como lo reporta la Management API de RabbitMQ.
 * origen distingue los bindings de la topologia de application.yml de los
 * creados en caliente por la API.
 */
public record BindingView(
        String exchange,
        String cola,
        String routingKey,
        String origen) {
}
