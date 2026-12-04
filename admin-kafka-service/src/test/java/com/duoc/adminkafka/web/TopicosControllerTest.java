package com.duoc.adminkafka.web;

import com.duoc.adminkafka.error.GlobalExceptionHandler;
import com.duoc.adminkafka.service.KafkaAdminService;
import com.duoc.adminkafka.web.dto.NuevoTopicoRequest;
import com.duoc.adminkafka.web.dto.TopicoView;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Pruebas de la API de topicos sin cluster Kafka:
 * validacion de entrada (400), alta correcta (201 + Location) y 404.
 */
@WebMvcTest(TopicosController.class)
@Import(GlobalExceptionHandler.class)
class TopicosControllerTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper mapper;

    @MockBean
    private KafkaAdminService service;

    @Test
    void rechazaNombreConEspacios() throws Exception {
        NuevoTopicoRequest request = new NuevoTopicoRequest();
        request.setNombre("nombre con espacios");

        mvc.perform(post("/topicos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.nombre").exists());
    }

    @Test
    void creaTopicoYDevuelveLocation() throws Exception {
        TopicoView vista = new TopicoView(
                "pedidos.eventos", 3, 2, false,
                Map.of("cleanup.policy", "delete"), List.of());
        when(service.crearTopico(any())).thenReturn(vista);

        NuevoTopicoRequest request = new NuevoTopicoRequest();
        request.setNombre("pedidos.eventos");

        mvc.perform(post("/topicos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/topicos/pedidos.eventos"))
                .andExpect(jsonPath("$.nombre").value("pedidos.eventos"))
                .andExpect(jsonPath("$.particiones").value(3));
    }

    @Test
    void topicoInexistenteDevuelve404() throws Exception {
        when(service.obtenerTopico("no-existe"))
                .thenThrow(new NoSuchElementException("no existe el topico 'no-existe'"));

        mvc.perform(get("/topicos/no-existe"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("no existe el topico 'no-existe'"));
    }
}
