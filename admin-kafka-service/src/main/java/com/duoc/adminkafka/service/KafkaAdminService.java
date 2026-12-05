package com.duoc.adminkafka.service;

import com.duoc.adminkafka.config.KafkaAdminProperties;
import com.duoc.adminkafka.error.KafkaAdminException;
import com.duoc.adminkafka.web.dto.ActualizarTopicoRequest;
import com.duoc.adminkafka.web.dto.GrupoDetalleView;
import com.duoc.adminkafka.web.dto.GrupoView;
import com.duoc.adminkafka.web.dto.NuevoTopicoRequest;
import com.duoc.adminkafka.web.dto.TopicoView;
import org.apache.kafka.clients.admin.AdminClient;
import org.apache.kafka.clients.admin.AlterConfigOp;
import org.apache.kafka.clients.admin.Config;
import org.apache.kafka.clients.admin.ConfigEntry;
import org.apache.kafka.clients.admin.ConsumerGroupDescription;
import org.apache.kafka.clients.admin.ConsumerGroupListing;
import org.apache.kafka.clients.admin.ListConsumerGroupsOptions;
import org.apache.kafka.clients.admin.ListOffsetsResult;
import org.apache.kafka.clients.admin.NewPartitions;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.admin.OffsetSpec;
import org.apache.kafka.clients.admin.TopicDescription;
import org.apache.kafka.clients.consumer.OffsetAndMetadata;
import org.apache.kafka.common.KafkaFuture;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.config.ConfigResource;
import org.apache.kafka.common.errors.GroupNotEmptyException;
import org.apache.kafka.common.errors.UnknownTopicOrPartitionException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Toda la administracion de Kafka pasa por AdminClient.
 *
 * Operaciones de topicos:
 *   - listar y describir (particiones, replicas, ISR, configuraciones)
 *   - crear con particiones, factor de replicacion y retencion
 *   - modificar particiones (solo crecer) y configuraciones (incremental)
 *   - borrar
 *
 * Operaciones de consumer groups:
 *   - listar con estado, miembros, topicos y lag total
 *   - describir con lag por particion
 *   - borrar (solo si esta inactivo)
 *   - reiniciar offsets a earliest o latest
 */
@Service
public class KafkaAdminService {

    private static final Logger log = LoggerFactory.getLogger(KafkaAdminService.class);
    private static final long ESPERA_SEGUNDOS = 15;

    private final AdminClient admin;
    private final KafkaAdminProperties props;

    public KafkaAdminService(AdminClient admin, KafkaAdminProperties props) {
        this.admin = admin;
        this.props = props;
    }

    // ------------------------------------------------------------------
    // Topicos
    // ------------------------------------------------------------------

    public List<TopicoView> listarTopicos() {
        Set<String> nombres = esperar(admin.listTopics().names(), "listar topicos");
        if (nombres.isEmpty()) {
            return List.of();
        }

        Map<String, TopicDescription> descripciones = esperar(
                admin.describeTopics(nombres).allTopicNames(), "describir topicos");

        List<ConfigResource> recursos = nombres.stream()
                .map(n -> new ConfigResource(ConfigResource.Type.TOPIC, n))
                .toList();
        Map<ConfigResource, Config> configuraciones = esperar(
                admin.describeConfigs(recursos).all(), "leer configuraciones de topicos");

        return nombres.stream()
                .sorted()
                .map(nombre -> aVista(
                        descripciones.get(nombre),
                        configuraciones.get(new ConfigResource(ConfigResource.Type.TOPIC, nombre))))
                .toList();
    }

    public TopicoView obtenerTopico(String nombre) {
        Map<String, TopicDescription> descripciones = esperar(
                admin.describeTopics(List.of(nombre)).allTopicNames(),
                "describir topico " + nombre);
        TopicDescription descripcion = descripciones.get(nombre);
        if (descripcion == null) {
            throw new NoSuchElementException("topico inexistente: " + nombre);
        }

        ConfigResource recurso = new ConfigResource(ConfigResource.Type.TOPIC, nombre);
        Config config = esperar(
                admin.describeConfigs(List.of(recurso)).all(),
                "leer configuraciones de " + nombre).get(recurso);

        return aVista(descripcion, config);
    }

    public TopicoView crearTopico(NuevoTopicoRequest request) {
        Map<String, String> config = new LinkedHashMap<>();
        config.put("cleanup.policy", request.getCleanupPolicy());
        config.put("retention.ms", String.valueOf(request.getRetencionMs()));
        config.put("min.insync.replicas",
                String.valueOf(Math.min(props.getMinInsyncReplicas(), request.getReplicas())));
        if (request.getConfiguraciones() != null) {
            config.putAll(request.getConfiguraciones());
        }

        NewTopic nuevo = new NewTopic(request.getNombre(), request.getParticiones(), request.getReplicas())
                .configs(config);

        esperar(admin.createTopics(List.of(nuevo)).all(), "crear topico " + request.getNombre());
        log.info("[admin-kafka] topico {} creado (particiones={}, replicas={}, cleanup={}, retentionMs={})",
                request.getNombre(), request.getParticiones(), request.getReplicas(),
                request.getCleanupPolicy(), request.getRetencionMs());

        // La metadata del topico recien creado puede tardar unos milisegundos en
        // propagarse a todos los brokers. Sin esta espera, el describe inmediato
        // lanzaba UnknownTopicOrPartitionException y el POST respondia 404
        // aunque el topico ya existia. Se reintenta el describe por un lapso corto.
        long limite = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        KafkaAdminException ultimoFallo = null;
        while (System.nanoTime() < limite) {
            try {
                return obtenerTopico(request.getNombre());
            } catch (KafkaAdminException e) {
                if (!(e.getCause() instanceof UnknownTopicOrPartitionException)) {
                    throw e;
                }
                ultimoFallo = e;
                try {
                    Thread.sleep(100L);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw new KafkaAdminException(
                            "operacion interrumpida: esperar topico " + request.getNombre(), ie);
                }
            }
        }
        throw ultimoFallo != null
                ? ultimoFallo
                : new KafkaAdminException("topico no visible tras crearlo: " + request.getNombre(), null);
    }

    public TopicoView actualizarTopico(String nombre, ActualizarTopicoRequest request) {
        TopicoView actual = obtenerTopico(nombre);

        if (request.getParticiones() != null) {
            if (request.getParticiones() < actual.particiones()) {
                throw new IllegalArgumentException(
                        "Kafka solo permite aumentar particiones: actual=" + actual.particiones()
                                + ", solicitado=" + request.getParticiones());
            }
            if (request.getParticiones() > actual.particiones()) {
                esperar(admin.createPartitions(Map.of(nombre,
                                NewPartitions.increaseTo(request.getParticiones()))).all(),
                        "aumentar particiones de " + nombre);
                log.info("[admin-kafka] topico {}: particiones {} -> {}",
                        nombre, actual.particiones(), request.getParticiones());
            }
        }

        Map<String, String> cambios = new LinkedHashMap<>();
        if (request.getRetencionMs() != null) {
            cambios.put("retention.ms", String.valueOf(request.getRetencionMs()));
        }
        if (request.getCleanupPolicy() != null) {
            cambios.put("cleanup.policy", request.getCleanupPolicy());
        }
        if (request.getConfiguraciones() != null) {
            cambios.putAll(request.getConfiguraciones());
        }

        if (!cambios.isEmpty()) {
            List<AlterConfigOp> operaciones = cambios.entrySet().stream()
                    .map(e -> new AlterConfigOp(
                            new ConfigEntry(e.getKey(), e.getValue()), AlterConfigOp.OpType.SET))
                    .toList();
            ConfigResource recurso = new ConfigResource(ConfigResource.Type.TOPIC, nombre);
            esperar(admin.incrementalAlterConfigs(Map.of(recurso, operaciones)).all(),
                    "modificar configuracion de " + nombre);
            log.info("[admin-kafka] topico {}: configuraciones actualizadas {}", nombre, cambios.keySet());
        }

        return obtenerTopico(nombre);
    }

    public void eliminarTopico(String nombre) {
        esperar(admin.deleteTopics(List.of(nombre)).all(), "borrar topico " + nombre);
        log.info("[admin-kafka] topico {} eliminado", nombre);
    }

    // ------------------------------------------------------------------
    // Consumer groups
    // ------------------------------------------------------------------

    public List<GrupoView> listarGrupos() {
        Collection<ConsumerGroupListing> listado = esperar(
                admin.listConsumerGroups(new ListConsumerGroupsOptions()).all(),
                "listar consumer groups");

        return listado.stream()
                .sorted(Comparator.comparing(ConsumerGroupListing::groupId))
                .map(this::aVistaGrupo)
                .toList();
    }

    public GrupoDetalleView obtenerGrupo(String grupo) {
        ConsumerGroupDescription descripcion = describirGrupo(grupo);

        Map<TopicPartition, OffsetAndMetadata> confirmados = offsetsConfirmados(grupo);
        Map<TopicPartition, Long> finales = offsetsFinales(confirmados.keySet());

        List<GrupoDetalleView.ParticionLagView> particiones = new ArrayList<>();
        long lagTotal = 0L;
        for (Map.Entry<TopicPartition, OffsetAndMetadata> entrada : confirmados.entrySet()) {
            TopicPartition tp = entrada.getKey();
            long consumido = entrada.getValue().offset();
            Long fin = finales.get(tp);
            Long lag = fin == null ? null : Math.max(0L, fin - consumido);
            if (lag != null) {
                lagTotal += lag;
            }
            particiones.add(new GrupoDetalleView.ParticionLagView(
                    tp.topic(), tp.partition(), consumido, fin, lag));
        }
        particiones.sort(Comparator
                .comparing(GrupoDetalleView.ParticionLagView::topico)
                .thenComparingInt(GrupoDetalleView.ParticionLagView::particion));

        List<GrupoDetalleView.MiembroView> miembros = descripcion.members().stream()
                .map(m -> new GrupoDetalleView.MiembroView(
                        m.consumerId(),
                        m.clientId(),
                        m.host(),
                        m.assignment().topicPartitions().stream()
                                .map(tp -> tp.topic() + "-" + tp.partition())
                                .sorted()
                                .toList()))
                .toList();

        return new GrupoDetalleView(
                descripcion.groupId(),
                descripcion.state().toString(),
                descripcion.coordinator() != null ? descripcion.coordinator().toString() : null,
                descripcion.members().size(),
                miembros,
                particiones,
                lagTotal);
    }

    public void eliminarGrupo(String grupo) {
        try {
            esperar(admin.deleteConsumerGroups(List.of(grupo)).all(), "borrar consumer group " + grupo);
        } catch (KafkaAdminException e) {
            if (e.getCause() instanceof GroupNotEmptyException) {
                throw new IllegalArgumentException(
                        "el grupo " + grupo + " tiene consumidores activos; detenlos antes de borrarlo");
            }
            throw e;
        }
        log.info("[admin-kafka] consumer group {} eliminado", grupo);
    }

    /**
     * Reinicia los offsets confirmados del grupo a earliest o latest. Requiere
     * que el grupo este inactivo (sin consumidores conectados).
     */
    public GrupoDetalleView reiniciarGrupo(String grupo, String punto) {
        OffsetSpec especificacion = "latest".equalsIgnoreCase(punto)
                ? OffsetSpec.latest()
                : OffsetSpec.earliest();

        Map<TopicPartition, OffsetAndMetadata> confirmados = offsetsConfirmados(grupo);
        if (confirmados.isEmpty()) {
            throw new NoSuchElementException(
                    "el grupo " + grupo + " no tiene offsets confirmados para reiniciar");
        }

        Map<TopicPartition, OffsetSpec> consulta = new HashMap<>();
        confirmados.keySet().forEach(tp -> consulta.put(tp, especificacion));
        Map<TopicPartition, ListOffsetsResult.ListOffsetsResultInfo> destinos = esperar(
                admin.listOffsets(consulta).all(), "calcular offsets de reinicio");

        Map<TopicPartition, OffsetAndMetadata> nuevos = new HashMap<>();
        for (TopicPartition tp : confirmados.keySet()) {
            ListOffsetsResult.ListOffsetsResultInfo info = destinos.get(tp);
            if (info != null) {
                nuevos.put(tp, new OffsetAndMetadata(info.offset()));
            }
        }

        try {
            esperar(admin.alterConsumerGroupOffsets(grupo, nuevos).all(),
                    "reiniciar offsets de " + grupo);
        } catch (KafkaAdminException e) {
            throw new IllegalArgumentException(
                    "no se pudieron reiniciar los offsets de " + grupo
                            + " (deten los consumidores y reintenta): " + e.getCause().getMessage());
        }
        log.info("[admin-kafka] consumer group {}: offsets reiniciados a {}", grupo, punto);
        return obtenerGrupo(grupo);
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    private GrupoView aVistaGrupo(ConsumerGroupListing listado) {
        String grupo = listado.groupId();
        long lag = -1L;
        Set<String> topicos = new LinkedHashSet<>();
        try {
            Map<TopicPartition, OffsetAndMetadata> confirmados = offsetsConfirmados(grupo);
            topicos.addAll(confirmados.keySet().stream().map(TopicPartition::topic).toList());
            Map<TopicPartition, Long> finales = offsetsFinales(confirmados.keySet());
            lag = 0L;
            for (Map.Entry<TopicPartition, OffsetAndMetadata> e : confirmados.entrySet()) {
                Long fin = finales.get(e.getKey());
                if (fin != null) {
                    lag += Math.max(0L, fin - e.getValue().offset());
                }
            }
        } catch (RuntimeException e) {
            log.debug("[admin-kafka] no se pudo calcular el lag de {}: {}", grupo, e.getMessage());
        }

        return new GrupoView(
                grupo,
                listado.state().map(Enum::toString).orElse("UNKNOWN"),
                listado.isSimpleConsumerGroup() ? 0 : miembros(grupo),
                topicos,
                lag,
                listado.isSimpleConsumerGroup());
    }

    private int miembros(String grupo) {
        try {
            return describirGrupo(grupo).members().size();
        } catch (RuntimeException e) {
            log.debug("[admin-kafka] no se pudo describir el grupo {}: {}", grupo, e.getMessage());
            return 0;
        }
    }

    private ConsumerGroupDescription describirGrupo(String grupo) {
        Map<String, ConsumerGroupDescription> descripciones = esperar(
                admin.describeConsumerGroups(List.of(grupo)).all(),
                "describir consumer group " + grupo);
        ConsumerGroupDescription descripcion = descripciones.get(grupo);
        if (descripcion == null) {
            throw new NoSuchElementException("consumer group inexistente: " + grupo);
        }
        return descripcion;
    }

    private Map<TopicPartition, OffsetAndMetadata> offsetsConfirmados(String grupo) {
        return esperar(admin.listConsumerGroupOffsets(grupo).partitionsToOffsetAndMetadata(),
                "leer offsets del grupo " + grupo);
    }

    private Map<TopicPartition, Long> offsetsFinales(Set<TopicPartition> particiones) {
        if (particiones.isEmpty()) {
            return Map.of();
        }
        Map<TopicPartition, OffsetSpec> consulta = new HashMap<>();
        particiones.forEach(tp -> consulta.put(tp, OffsetSpec.latest()));
        Map<TopicPartition, ListOffsetsResult.ListOffsetsResultInfo> result = esperar(
                admin.listOffsets(consulta).all(), "leer ultimos offsets");

        Map<TopicPartition, Long> offsets = new HashMap<>();
        result.forEach((tp, info) -> offsets.put(tp, info.offset()));
        return offsets;
    }

    private TopicoView aVista(TopicDescription descripcion, Config config) {
        Map<String, String> configuraciones = new TreeMap<>();
        if (config != null) {
            for (ConfigEntry entrada : config.entries()) {
                if (!entrada.isDefault() && !entrada.isSensitive()) {
                    configuraciones.put(entrada.name(), entrada.value());
                }
            }
        }

        List<TopicoView.ParticionView> particiones = descripcion.partitions().stream()
                .map(p -> new TopicoView.ParticionView(
                        p.partition(),
                        p.leader() != null ? p.leader().id() : -1,
                        p.replicas().stream().map(n -> n.id()).toList(),
                        p.isr().stream().map(n -> n.id()).toList()))
                .toList();

        int replicas = descripcion.partitions().isEmpty()
                ? 0
                : descripcion.partitions().get(0).replicas().size();

        return new TopicoView(
                descripcion.name(),
                descripcion.partitions().size(),
                replicas,
                descripcion.isInternal(),
                configuraciones,
                particiones);
    }

    private <T> T esperar(KafkaFuture<T> futuro, String contexto) {
        try {
            return futuro.get(ESPERA_SEGUNDOS, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new KafkaAdminException("operacion interrumpida: " + contexto, e);
        } catch (ExecutionException e) {
            Throwable causa = e.getCause() != null ? e.getCause() : e;
            log.warn("[admin-kafka] fallo al {}: {}", contexto, causa.toString());
            throw new KafkaAdminException(contexto + ": " + causa.getMessage(), causa);
        } catch (TimeoutException e) {
            log.warn("[admin-kafka] timeout al {}", contexto);
            throw new KafkaAdminException("timeout al " + contexto, e);
        }
    }
}
