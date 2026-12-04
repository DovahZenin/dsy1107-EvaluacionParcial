package com.duoc.adminrabbit.error;

/** La Management API de RabbitMQ no responde o rechaza la consulta. */
public class ManagementApiException extends RuntimeException {

    public ManagementApiException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}
