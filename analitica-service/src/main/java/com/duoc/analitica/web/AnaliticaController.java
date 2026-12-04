package com.duoc.analitica.web;

import com.duoc.analitica.analitica.AnaliticaService;
import com.duoc.analitica.analitica.ResumenAnalitica;
import com.duoc.analitica.config.KafkaTopicsProperties;
import com.duoc.analitica.kafka.EventoSolicitudKafka;
import com.duoc.analitica.web.dto.EventoRecienteView;
import com.duoc.analitica.web.dto.ResumenView;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * API del servicio de analitica.
 *
 *   GET  /api/analitica/resumen   agregado actual + ultimo snapshot de Kafka
 *   GET  /api/analitica/eventos   ultimos eventos procesados
 *   GET  /api/analitica/estado    topologia y grupos usados (para la demo)
 *   POST /api/analitica/simular   publica un evento de ejemplo en el topico
 */
@RestController
@RequestMapping("/api/analitica")
public class AnaliticaController {

    private final ResumenAnalitica resumen;
    private final AnaliticaService analiticaService;
    private final KafkaTopicsProperties props;

    public AnaliticaController(ResumenAnalitica resumen,
                               AnaliticaService analiticaService,
                               KafkaTopicsProperties props) {
        this.resumen = resumen;
        this.analiticaService = analiticaService;
        this.props = props;
    }

    @GetMapping("/resumen")
    public ResumenView resumen() {
        return resumen.vista();
    }

    @GetMapping("/eventos")
    public List<EventoRecienteView> eventos(
            @RequestParam(name = "limite", defaultValue = "25") int limite) {
        return resumen.recientes(limite);
    }

    @GetMapping("/estado")
    public Map<String, Object> estado() {
        Map<String, Object> estado = new LinkedHashMap<>();
        estado.put("servicio", "analitica-service");
        estado.put("topicEventos", props.getTopicEventos());
        estado.put("topicAnalitica", props.getTopicAnalitica());
        estado.put("topicDlt", props.getTopicDlt());
        estado.put("grupoAnalitica", props.getGrupos().getAnalitica());
        estado.put("grupoResumen", props.getGrupos().getResumen());
        estado.put("grupoDlt", props.getGrupos().getDlt());
        estado.put("particiones", props.getParticiones());
        estado.put("concurrencia", props.getConcurrencia());
        return estado;
    }

    @PostMapping("/simular")
    public ResponseEntity<EventoSolicitudKafka> simular(
            @RequestParam(name = "tipo", defaultValue = "VACACIONES") String tipo,
            @RequestParam(name = "usuarioId", defaultValue = "usuario-demo") String usuarioId,
            @RequestParam(name = "descripcion", required = false) String descripcion) {
        EventoSolicitudKafka evento = analiticaService.simular(tipo, usuarioId, descripcion);
        return ResponseEntity.accepted().body(evento);
    }
}
