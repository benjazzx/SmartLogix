package User.example.Users.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

// Petición para crear un tópico de Kafka con sus particiones, factor de replicación
// y parámetros de administración (retención y cleanup policy).
@Data
public class TopicRequestDto {

    @NotBlank(message = "El nombre del tópico no puede estar vacío")
    @Size(max = 249, message = "El nombre del tópico no puede superar 249 caracteres")
    @Pattern(regexp = "^[a-zA-Z0-9._-]+$", message = "El nombre solo puede tener letras, números, puntos, guiones y guiones bajos")
    private String nombre;

    @NotNull(message = "Debe indicar el número de particiones")
    @Positive(message = "Las particiones deben ser mayor que 0")
    @Max(value = 100, message = "No se permiten más de 100 particiones")
    private Integer particiones;

    @NotNull(message = "Debe indicar el factor de replicación")
    @Positive(message = "El factor de replicación debe ser mayor que 0")
    @Max(value = 10, message = "El factor de replicación no puede superar 10")
    private Integer replicacion;

    // Opcional: milisegundos que Kafka retiene los mensajes antes de borrarlos.
    @Positive(message = "La retención debe ser mayor que 0")
    private Long retentionMs;

    // Opcional: política de limpieza del log (delete = por retención, compact = por clave).
    @Pattern(regexp = "^(delete|compact|compact,delete|delete,compact)$",
            message = "cleanupPolicy debe ser 'delete', 'compact' o 'compact,delete'")
    private String cleanupPolicy;
}
