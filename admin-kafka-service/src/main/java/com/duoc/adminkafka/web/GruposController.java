package com.duoc.adminkafka.web;

import com.duoc.adminkafka.service.KafkaAdminService;
import com.duoc.adminkafka.web.dto.GrupoDetalleView;
import com.duoc.adminkafka.web.dto.GrupoView;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * API de consumer groups:
 *   GET    /grupos                 lista grupos con estado, miembros y lag
 *   GET    /grupos/{grupo}         detalle con lag por particion
 *   DELETE /grupos/{grupo}         borra un grupo inactivo (204)
 *   POST   /grupos/{grupo}/reiniciar?punto=earliest|latest
 *                                  reinicia offsets para volver a consumir
 */
@RestController
@RequestMapping("/grupos")
public class GruposController {

    private final KafkaAdminService service;

    public GruposController(KafkaAdminService service) {
        this.service = service;
    }

    @GetMapping
    public List<GrupoView> listar() {
        return service.listarGrupos();
    }

    @GetMapping("/{grupo}")
    public GrupoDetalleView obtener(@PathVariable String grupo) {
        return service.obtenerGrupo(grupo);
    }

    @DeleteMapping("/{grupo}")
    public ResponseEntity<Void> eliminar(@PathVariable String grupo) {
        service.eliminarGrupo(grupo);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{grupo}/reiniciar")
    public GrupoDetalleView reiniciar(
            @PathVariable String grupo,
            @RequestParam(name = "punto", defaultValue = "earliest") String punto) {
        return service.reiniciarGrupo(grupo, punto);
    }
}
