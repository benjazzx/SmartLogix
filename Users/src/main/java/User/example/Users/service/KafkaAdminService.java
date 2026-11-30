package User.example.Users.service;

import User.example.Users.dto.TopicConfigUpdateDto;
import User.example.Users.dto.TopicRequestDto;
import User.example.Users.exception.KafkaAdminException;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.admin.AdminClient;
import org.apache.kafka.clients.admin.AlterConfigOp;
import org.apache.kafka.clients.admin.Config;
import org.apache.kafka.clients.admin.ConfigEntry;
import org.apache.kafka.clients.admin.ConsumerGroupDescription;
import org.apache.kafka.clients.admin.ConsumerGroupListing;
import org.apache.kafka.clients.admin.ListTopicsOptions;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.admin.TopicDescription;
import org.apache.kafka.common.config.ConfigResource;
import org.apache.kafka.common.errors.TopicExistsException;
import org.apache.kafka.common.errors.UnknownTopicOrPartitionException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.stream.Collectors;

/**
 * Administración de tópicos y consumer groups de Kafka mediante el AdminClient.
 * Permite crear, listar, modificar la configuración y eliminar tópicos, además de
 * inspeccionar los grupos de consumidores. Los tópicos que usa la propia aplicación
 * (y los internos de Kafka, con prefijo "_") se pueden consultar pero no eliminar.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class KafkaAdminService {

    private static final String PREFIJO_INTERNO = "_";
    private static final String CFG_RETENTION = "retention.ms";
    private static final String CFG_CLEANUP = "cleanup.policy";

    private final AdminClient kafkaAdminClient;

    // Tópicos que usa la propia aplicación: consultables pero no eliminables.
    @Value("${kafka.admin.protected-topics:}")
    private String protectedTopics;

    // ── Tópicos ──────────────────────────────────────────────────────────────

    public List<Map<String, Object>> listarTopics() {
        try {
            Set<String> nombres = kafkaAdminClient
                    .listTopics(new ListTopicsOptions().listInternal(true))
                    .names().get();

            Map<String, TopicDescription> descripciones =
                    kafkaAdminClient.describeTopics(nombres).allTopicNames().get();

            List<Map<String, Object>> resultado = new ArrayList<>();
            for (TopicDescription d : descripciones.values()) {
                resultado.add(resumenTopic(d));
            }
            resultado.sort((a, b) -> String.valueOf(a.get("nombre")).compareTo(String.valueOf(b.get("nombre"))));
            return resultado;
        } catch (ExecutionException e) {
            throw traducir(e, "listar los tópicos");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new KafkaAdminException("Se interrumpió la consulta de tópicos", e);
        }
    }

    public void crearTopic(TopicRequestDto dto) {
        NewTopic nuevo = new NewTopic(dto.getNombre(), dto.getParticiones(), dto.getReplicacion().shortValue());

        Map<String, String> configs = new HashMap<>();
        if (dto.getRetentionMs() != null) {
            configs.put(CFG_RETENTION, String.valueOf(dto.getRetentionMs()));
        }
        if (dto.getCleanupPolicy() != null && !dto.getCleanupPolicy().isBlank()) {
            configs.put(CFG_CLEANUP, dto.getCleanupPolicy());
        }
        if (!configs.isEmpty()) {
            nuevo.configs(configs);
        }

        try {
            kafkaAdminClient.createTopics(List.of(nuevo)).all().get();
            log.info("[KafkaAdmin] Tópico creado: {} (particiones={}, replicacion={}, configs={})",
                    dto.getNombre(), dto.getParticiones(), dto.getReplicacion(), configs);
        } catch (ExecutionException e) {
            throw traducir(e, "crear el tópico '" + dto.getNombre() + "'");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new KafkaAdminException("Se interrumpió la creación del tópico", e);
        }
    }

    public void actualizarConfig(String nombre, TopicConfigUpdateDto dto) {
        validarExiste(nombre);

        ConfigResource recurso = new ConfigResource(ConfigResource.Type.TOPIC, nombre);
        List<AlterConfigOp> cambios = new ArrayList<>();
        if (dto.getRetentionMs() != null) {
            cambios.add(new AlterConfigOp(
                    new ConfigEntry(CFG_RETENTION, String.valueOf(dto.getRetentionMs())), AlterConfigOp.OpType.SET));
        }
        if (dto.getCleanupPolicy() != null && !dto.getCleanupPolicy().isBlank()) {
            cambios.add(new AlterConfigOp(
                    new ConfigEntry(CFG_CLEANUP, dto.getCleanupPolicy()), AlterConfigOp.OpType.SET));
        }

        try {
            kafkaAdminClient.incrementalAlterConfigs(Map.of(recurso, cambios)).all().get();
            log.info("[KafkaAdmin] Config actualizada para tópico {}: retentionMs={}, cleanupPolicy={}",
                    nombre, dto.getRetentionMs(), dto.getCleanupPolicy());
        } catch (ExecutionException e) {
            throw traducir(e, "actualizar la configuración del tópico '" + nombre + "'");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new KafkaAdminException("Se interrumpió la actualización de configuración", e);
        }
    }

    public void eliminarTopic(String nombre) {
        validarNoInterno(nombre);
        validarNoProtegido(nombre);
        try {
            kafkaAdminClient.deleteTopics(List.of(nombre)).all().get();
            log.info("[KafkaAdmin] Tópico eliminado: {}", nombre);
        } catch (ExecutionException e) {
            throw traducir(e, "eliminar el tópico '" + nombre + "'");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new KafkaAdminException("Se interrumpió la eliminación del tópico", e);
        }
    }

    // ── Consumer groups ────────────────────────────────────────────────────────

    public List<Map<String, Object>> listarConsumerGroups() {
        try {
            Collection<ConsumerGroupListing> grupos = kafkaAdminClient.listConsumerGroups().all().get();
            return grupos.stream()
                    .map(g -> {
                        Map<String, Object> m = new LinkedHashMap<>();
                        m.put("groupId", g.groupId());
                        m.put("estado", g.state().map(Enum::toString).orElse("DESCONOCIDO"));
                        return m;
                    })
                    .sorted((a, b) -> String.valueOf(a.get("groupId")).compareTo(String.valueOf(b.get("groupId"))))
                    .toList();
        } catch (ExecutionException e) {
            throw traducir(e, "listar los consumer groups");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new KafkaAdminException("Se interrumpió la consulta de consumer groups", e);
        }
    }

    public Map<String, Object> describirConsumerGroup(String groupId) {
        try {
            ConsumerGroupDescription d = kafkaAdminClient
                    .describeConsumerGroups(List.of(groupId)).all().get().get(groupId);
            if (d == null) {
                throw new EntityNotFoundException("Consumer group no encontrado: " + groupId);
            }

            List<Map<String, Object>> miembros = d.members().stream().map(m -> {
                Map<String, Object> info = new LinkedHashMap<>();
                info.put("consumerId", m.consumerId());
                info.put("clientId", m.clientId());
                info.put("host", m.host());
                info.put("particionesAsignadas", m.assignment().topicPartitions().stream()
                        .map(tp -> tp.topic() + "-" + tp.partition()).sorted().toList());
                return info;
            }).toList();

            Map<String, Object> resumen = new LinkedHashMap<>();
            resumen.put("groupId", d.groupId());
            resumen.put("estado", d.state().toString());
            resumen.put("coordinador", d.coordinator().host() + ":" + d.coordinator().port());
            resumen.put("miembros", miembros);
            return resumen;
        } catch (ExecutionException e) {
            throw traducir(e, "describir el consumer group '" + groupId + "'");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new KafkaAdminException("Se interrumpió la descripción del consumer group", e);
        }
    }

    // ── Helpers ────────────────────────────────────────────────────────────────

    private Map<String, Object> resumenTopic(TopicDescription d) {
        int particiones = d.partitions().size();
        int replicacion = d.partitions().isEmpty() ? 0 : d.partitions().get(0).replicas().size();

        Map<String, Object> configs = leerConfigs(d.name());

        Map<String, Object> resumen = new LinkedHashMap<>();
        resumen.put("nombre", d.name());
        resumen.put("particiones", particiones);
        resumen.put("replicacion", replicacion);
        resumen.put("retentionMs", configs.get(CFG_RETENTION));
        resumen.put("cleanupPolicy", configs.get(CFG_CLEANUP));
        resumen.put("interno", d.isInternal());
        resumen.put("protegido", d.isInternal() || esProtegido(d.name()));
        return resumen;
    }

    private Map<String, Object> leerConfigs(String nombre) {
        ConfigResource recurso = new ConfigResource(ConfigResource.Type.TOPIC, nombre);
        Map<String, Object> salida = new HashMap<>();
        try {
            Config config = kafkaAdminClient.describeConfigs(List.of(recurso)).all().get().get(recurso);
            if (config != null) {
                ConfigEntry retention = config.get(CFG_RETENTION);
                ConfigEntry cleanup = config.get(CFG_CLEANUP);
                salida.put(CFG_RETENTION, retention != null ? retention.value() : null);
                salida.put(CFG_CLEANUP, cleanup != null ? cleanup.value() : null);
            }
        } catch (ExecutionException e) {
            log.warn("[KafkaAdmin] No se pudo leer la config del tópico {}: {}", nombre, e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return salida;
    }

    private void validarExiste(String nombre) {
        try {
            kafkaAdminClient.describeTopics(List.of(nombre)).allTopicNames().get();
        } catch (ExecutionException e) {
            throw traducir(e, "verificar el tópico '" + nombre + "'");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new KafkaAdminException("Se interrumpió la verificación del tópico", e);
        }
    }

    private void validarNoInterno(String nombre) {
        if (nombre != null && nombre.startsWith(PREFIJO_INTERNO)) {
            throw new IllegalArgumentException("Los tópicos internos de Kafka (prefijo '_') no se pueden eliminar");
        }
    }

    private void validarNoProtegido(String nombre) {
        if (esProtegido(nombre)) {
            throw new IllegalArgumentException(
                    "'" + nombre + "' es un tópico que usa la propia aplicación y no se puede eliminar");
        }
    }

    private boolean esProtegido(String nombre) {
        Set<String> protegidos = Arrays.stream(protectedTopics.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toSet());
        return nombre != null && protegidos.contains(nombre);
    }

    // Traduce las excepciones del AdminClient a errores HTTP coherentes con el resto de la app.
    private RuntimeException traducir(ExecutionException e, String contexto) {
        Throwable causa = e.getCause() != null ? e.getCause() : e;
        if (causa instanceof UnknownTopicOrPartitionException) {
            return new EntityNotFoundException("Tópico no encontrado");
        }
        if (causa instanceof TopicExistsException) {
            return new IllegalArgumentException("El tópico ya existe");
        }
        log.error("[KafkaAdmin] No se pudo {}: {}", contexto, causa.getMessage());
        return new KafkaAdminException("No se pudo " + contexto, causa);
    }
}
