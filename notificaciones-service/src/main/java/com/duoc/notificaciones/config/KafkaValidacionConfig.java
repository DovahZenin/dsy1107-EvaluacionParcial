package com.duoc.notificaciones.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.KafkaListenerConfigurer;
import org.springframework.kafka.config.KafkaListenerEndpointRegistrar;
import org.springframework.validation.Validator;

/**
 * Habilita Bean Validation en los metodos @KafkaListener.
 *
 * Spring Kafka solo aplica @Valid si el MessageHandlerMethodFactory tiene un
 * Validator. Se registra aqui el mismo LocalValidatorFactoryBean que crea
 * Spring Boot, de modo que las anotaciones del DTO (@NotBlank, @NotNull, @Min)
 * se evalúan antes de invocar al consumidor y una violacion termina en el DLT.
 */
@Configuration
public class KafkaValidacionConfig implements KafkaListenerConfigurer {

    private final Validator validator;

    public KafkaValidacionConfig(Validator validator) {
        this.validator = validator;
    }

    @Override
    public void configureKafkaListeners(KafkaListenerEndpointRegistrar registrar) {
        registrar.setValidator(validator);
    }
}
