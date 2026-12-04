package com.duoc.adminkafka.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * La vista Streaming del frontend (Vite en localhost:5173) consulta topicos y
 * consumer groups directo por HTTP. Sin CORS el navegador descarta la respuesta
 * y el panel muestra que el servicio no responde.
 *
 * Solo se permiten origenes locales: es una herramienta de operacion de demo,
 * no un endpoint publico.
 */
@Configuration
public class CorsConfig implements WebMvcConfigurer {

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/**")
                .allowedOriginPatterns("http://localhost:*", "http://127.0.0.1:*")
                .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
                .allowedHeaders("*");
    }
}
