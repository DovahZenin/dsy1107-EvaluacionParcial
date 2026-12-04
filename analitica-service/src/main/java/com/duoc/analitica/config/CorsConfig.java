package com.duoc.analitica.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * La vista Streaming del frontend (Vite en localhost:5173) consume este
 * servicio directo por HTTP, sin pasar por API Gateway. Sin esta configuracion
 * el navegador bloquea las respuestas por CORS y el panel reporta que el
 * servicio no esta disponible.
 *
 * Se limita a origenes locales porque estas APIs de operacion solo se usan en
 * la demo; no se exponen en la nube.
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
