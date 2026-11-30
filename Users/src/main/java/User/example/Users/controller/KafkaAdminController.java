package User.example.Users.controller;

import User.example.Users.dto.TopicConfigUpdateDto;
import User.example.Users.dto.TopicRequestDto;
import User.example.Users.service.KafkaAdminService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/kafka")
@Tag(name = "Kafka Admin", description = "Administración de tópicos y consumer groups de Kafka")
@RequiredArgsConstructor
public class KafkaAdminController {

    private final KafkaAdminService kafkaAdminService;

    // ── Tópicos ──────────────────────────────────────────────────────────────

    @Operation(summary = "Listar los tópicos con sus particiones, replicación y configuración")
    @GetMapping("/topics")
    public ResponseEntity<List<Map<String, Object>>> listarTopics() {
        return ResponseEntity.ok(kafkaAdminService.listarTopics());
    }

    @Operation(summary = "Crear un tópico con particiones, factor de replicación y config (retención, cleanup policy)")
    @PostMapping("/topics")
    public ResponseEntity<Void> crearTopic(@Valid @RequestBody TopicRequestDto dto) {
        kafkaAdminService.crearTopic(dto);
        return ResponseEntity.status(201).build();
    }

    @Operation(summary = "Modificar la configuración de un tópico (retención y/o cleanup policy)")
    @PatchMapping("/topics/{nombre}/config")
    public ResponseEntity<Void> actualizarConfig(@PathVariable String nombre,
                                                 @Valid @RequestBody TopicConfigUpdateDto dto) {
        kafkaAdminService.actualizarConfig(nombre, dto);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Eliminar un tópico (los tópicos de la aplicación e internos están protegidos)")
    @DeleteMapping("/topics/{nombre}")
    public ResponseEntity<Void> eliminarTopic(@PathVariable String nombre) {
        kafkaAdminService.eliminarTopic(nombre);
        return ResponseEntity.noContent().build();
    }

    // ── Consumer groups ────────────────────────────────────────────────────────

    @Operation(summary = "Listar los consumer groups")
    @GetMapping("/consumer-groups")
    public ResponseEntity<List<Map<String, Object>>> listarConsumerGroups() {
        return ResponseEntity.ok(kafkaAdminService.listarConsumerGroups());
    }

    @Operation(summary = "Inspeccionar un consumer group (estado, coordinador y miembros)")
    @GetMapping("/consumer-groups/{groupId}")
    public ResponseEntity<Map<String, Object>> describirConsumerGroup(@PathVariable String groupId) {
        return ResponseEntity.ok(kafkaAdminService.describirConsumerGroup(groupId));
    }
}
