package com.duoc.analitica.analitica;

import com.duoc.analitica.kafka.EventoSolicitudKafka;
import com.duoc.analitica.kafka.ResumenAnaliticaKafka;
import com.duoc.analitica.web.dto.EventoRecienteView;
import com.duoc.analitica.web.dto.ResumenView;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Estado en memoria del servicio de analitica.
 *
 * Los contadores se actualizan al consumir cada evento y el snapshot se publica
 * en el topico compactado. Todos los metodos son synchronized: los listeners
 * concurrentes (3 hilos por topico) no pueden dejar el agregado inconsistente.
 *
 * En un sistema real este estado viviria en Redis o en una tabla; aqui se usa
 * memoria porque el objetivo de la evaluacion es demostrar el flujo Kafka.
 */
@Component
public class ResumenAnalitica {

    private static final int MAX_EVENTOS_RECIENTES = 100;

    private final AtomicLong total = new AtomicLong();
    private final AtomicLong creadas = new AtomicLong();
    private final AtomicLong evaluadas = new AtomicLong();
    private final AtomicLong eliminadas = new AtomicLong();
    private final Map<String, Long> porTipo = new LinkedHashMap<>();
    private final Map<String, Long> porEstado = new LinkedHashMap<>();
    private final Deque<EventoRecienteView> recientes = new ArrayDeque<>();

    private volatile String ultimaActualizacion;
    private volatile ResumenAnaliticaKafka ultimoResumen;
    private volatile String ultimoEvento;
    private volatile Long ultimaSolicitudId;

    /** Aplica un evento nuevo y devuelve el snapshot para publicar. */
    public synchronized ResumenAnaliticaKafka registrar(EventoSolicitudKafka evento) {
        total.incrementAndGet();
        switch (evento.evento()) {
            case "solicitud.creada" -> creadas.incrementAndGet();
            case "solicitud.evaluada" -> evaluadas.incrementAndGet();
            case "solicitud.eliminada" -> eliminadas.incrementAndGet();
            default -> {
                // Evento desconocido: cuenta en el total, no en las categorias.
            }
        }
        if (evento.tipo() != null) {
            porTipo.merge(evento.tipo(), 1L, Long::sum);
        }
        if (evento.estado() != null) {
            porEstado.merge(evento.estado(), 1L, Long::sum);
        }

        ultimaActualizacion = Instant.now().toString();
        ultimoEvento = evento.evento();
        ultimaSolicitudId = evento.solicitudId();
        agregarReciente(evento);

        return snapshot();
    }

    /** Guarda el ultimo snapshot que llego del topico compactado. */
    public synchronized void aplicarResumen(ResumenAnaliticaKafka resumen) {
        this.ultimoResumen = resumen;
    }

    public synchronized ResumenView vista() {
        List<EventoRecienteView> lista = new ArrayList<>(recientes);
        return new ResumenView(
                total.get(),
                creadas.get(),
                evaluadas.get(),
                eliminadas.get(),
                new LinkedHashMap<>(porTipo),
                new LinkedHashMap<>(porEstado),
                ultimaActualizacion,
                ultimoResumen,
                lista);
    }

    public List<EventoRecienteView> recientes(int limite) {
        synchronized (this) {
            return new ArrayList<>(recientes).stream().limit(Math.max(0, limite)).toList();
        }
    }

    private void agregarReciente(EventoSolicitudKafka evento) {
        recientes.addFirst(new EventoRecienteView(
                evento.evento(),
                evento.solicitudId(),
                evento.tipo(),
                evento.estado(),
                evento.usuarioId(),
                evento.timestamp()));
        while (recientes.size() > MAX_EVENTOS_RECIENTES) {
            recientes.removeLast();
        }
    }

    private ResumenAnaliticaKafka snapshot() {
        return new ResumenAnaliticaKafka(
                UUID.randomUUID().toString(),
                total.get(),
                creadas.get(),
                evaluadas.get(),
                eliminadas.get(),
                new LinkedHashMap<>(porTipo),
                new LinkedHashMap<>(porEstado),
                ultimoEvento,
                ultimaSolicitudId,
                Instant.now().toString());
    }
}
