package com.duoc.adminrabbit.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Pedido para crear un binding entre un exchange y una cola existentes.
 * routingKey es obligatorio, pero puede ser vacio para exchanges fanout.
 */
public class NuevoBindingRequest {

    @NotBlank(message = "el exchange es obligatorio")
    @Size(max = 255)
    @Pattern(regexp = "^[a-zA-Z0-9._-]+$",
            message = "el exchange solo puede contener letras, numeros, punto, guion bajo y guion")
    private String exchange;

    @NotBlank(message = "la cola es obligatoria")
    @Size(max = 255)
    @Pattern(regexp = "^[a-zA-Z0-9._-]+$",
            message = "la cola solo puede contener letras, numeros, punto, guion bajo y guion")
    private String cola;

    @Size(max = 255)
    @Pattern(regexp = "^[a-zA-Z0-9.*_-]*$",
            message = "el routing key solo puede contener letras, numeros, punto, asterisco, guion bajo y guion")
    private String routingKey = "";

    public String getExchange() {
        return exchange;
    }

    public void setExchange(String exchange) {
        this.exchange = exchange;
    }

    public String getCola() {
        return cola;
    }

    public void setCola(String cola) {
        this.cola = cola;
    }

    public String getRoutingKey() {
        return routingKey;
    }

    public void setRoutingKey(String routingKey) {
        this.routingKey = routingKey;
    }
}
