package com.duoc.adminrabbit.web;

import com.duoc.adminrabbit.error.GlobalExceptionHandler;
import com.duoc.adminrabbit.error.ManagementApiException;
import com.duoc.adminrabbit.service.RabbitAdminService;
import com.duoc.adminrabbit.web.dto.BindingView;
import com.duoc.adminrabbit.web.dto.NuevoBindingRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Pruebas del CRUD de bindings exchange -> cola.
 * Cubre el alta, el listado y la traduccion de la Management API caida a 503.
 */
@WebMvcTest(BindingController.class)
@Import(GlobalExceptionHandler.class)
class BindingControllerTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper mapper;

    @MockBean
    private RabbitAdminService servicio;

    @Test
    void creaBinding() throws Exception {
        when(servicio.crearBinding(any()))
                .thenReturn(new BindingView("solicitudes.topic", "notificaciones.solicitud-creada",
                        "solicitud.creada", "sistema"));

        NuevoBindingRequest request = new NuevoBindingRequest();
        request.setExchange("solicitudes.topic");
        request.setCola("notificaciones.solicitud-creada");
        request.setRoutingKey("solicitud.creada");

        mvc.perform(post("/bindings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.exchange").value("solicitudes.topic"))
                .andExpect(jsonPath("$.cola").value("notificaciones.solicitud-creada"))
                .andExpect(jsonPath("$.origen").value("sistema"));
    }

    @Test
    void listaBindings() throws Exception {
        when(servicio.listarBindings()).thenReturn(List.of(
                new BindingView("solicitudes.topic", "auditoria.solicitudes", "solicitud.*", "sistema")));

        mvc.perform(get("/bindings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].cola").value("auditoria.solicitudes"));
    }

    @Test
    void managementCaidaDevuelve503() throws Exception {
        when(servicio.listarBindings())
                .thenThrow(new ManagementApiException("Management API no disponible", null));

        mvc.perform(get("/bindings"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value(503));
    }
}
