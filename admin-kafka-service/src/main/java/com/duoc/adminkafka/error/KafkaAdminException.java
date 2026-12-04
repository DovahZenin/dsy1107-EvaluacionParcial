package com.duoc.adminkafka.error;

/** Falla al hablar con el cluster Kafka; conserva la causa original del AdminClient. */
public class KafkaAdminException extends RuntimeException {

    public KafkaAdminException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}
