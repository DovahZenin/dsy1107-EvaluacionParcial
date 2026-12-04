package com.duoc.adminkafka.web;

import com.duoc.adminkafka.service.KafkaAdminService;
import com.duoc.adminkafka.web.dto.ActualizarTopicoRequest;
import com.duoc.adminkafka.web.dto.NuevoTopicoRequest;
import com.duoc.adminkafka.web.dto.TopicoView;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.util.List;

/**
 * API administradora de topicos:
 *   GET    /topicos            lista topicos con particiones, replicas y config
 *   GET    /topicos/{nombre}   detalle (404 si no existe)
 *   POST   /topicos            crea con particiones, replicas, retencion y cleanup
 *   PATCH  /topicos/{nombre}   aumenta particiones y/o cambia configuraciones
 *   DELETE /topicos/{nombre}   borra el topico (204)
 */
@RestController
@RequestMapping("/topicos")
public class TopicosController {

    private final KafkaAdminService service;

    public TopicosController(KafkaAdminService service) {
        this.service = service;
    }

    @GetMapping
    public List<TopicoView> listar() {
        return service.listarTopicos();
    }

    @GetMapping("/{nombre}")
    public TopicoView obtener(@PathVariable String nombre) {
        return service.obtenerTopico(nombre);
    }

    @PostMapping
    public ResponseEntity<TopicoView> crear(@Valid @RequestBody NuevoTopicoRequest request,
                                            UriComponentsBuilder builder) {
        TopicoView creado = service.crearTopico(request);
        URI ubicacion = builder.path("/topicos/{nombre}").buildAndExpand(creado.nombre()).toUri();
        return ResponseEntity.created(ubicacion).body(creado);
    }

    @PatchMapping("/{nombre}")
    public TopicoView actualizar(@PathVariable String nombre,
                                 @Valid @RequestBody ActualizarTopicoRequest request) {
        return service.actualizarTopico(nombre, request);
    }

    @DeleteMapping("/{nombre}")
    public ResponseEntity<Void> eliminar(@PathVariable String nombre) {
        service.eliminarTopico(nombre);
        return ResponseEntity.noContent().build();
    }
}
