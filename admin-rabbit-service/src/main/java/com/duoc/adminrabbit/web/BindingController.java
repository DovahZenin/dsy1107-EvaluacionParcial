package com.duoc.adminrabbit.web;

import com.duoc.adminrabbit.service.RabbitAdminService;
import com.duoc.adminrabbit.web.dto.BindingView;
import com.duoc.adminrabbit.web.dto.NuevoBindingRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * API administradora de bindings:
 *   GET    /bindings            lista los bindings de colas (Management API)
 *   POST   /bindings            une un exchange con una cola
 *   DELETE /bindings            elimina el binding indicado por query params
 *
 * DELETE usa query params porque un routing key puede contener puntos y
 * asteriscos, que en un path variable obligarian a escaparlos.
 */
@RestController
@RequestMapping("/bindings")
public class BindingController {

    private final RabbitAdminService servicio;

    public BindingController(RabbitAdminService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    public List<BindingView> listar() {
        return servicio.listarBindings();
    }

    @PostMapping
    public ResponseEntity<BindingView> crear(@Valid @RequestBody NuevoBindingRequest request) {
        BindingView vista = servicio.crearBinding(request);
        return ResponseEntity.ok(vista);
    }

    @DeleteMapping
    public ResponseEntity<Void> eliminar(
            @RequestParam String exchange,
            @RequestParam String cola,
            @RequestParam(defaultValue = "") String routingKey) {
        servicio.eliminarBinding(exchange, cola, routingKey);
        return ResponseEntity.noContent().build();
    }
}
