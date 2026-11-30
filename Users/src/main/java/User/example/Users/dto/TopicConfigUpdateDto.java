package User.example.Users.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import lombok.Data;

// Petición para modificar la configuración de un tópico existente. Ambos campos son
// opcionales pero al menos uno debe venir, si no la operación no tendría efecto.
@Data
public class TopicConfigUpdateDto {

    @Positive(message = "La retención debe ser mayor que 0")
    private Long retentionMs;

    @Pattern(regexp = "^(delete|compact|compact,delete|delete,compact)$",
            message = "cleanupPolicy debe ser 'delete', 'compact' o 'compact,delete'")
    private String cleanupPolicy;

    @JsonIgnore
    @AssertTrue(message = "Debe indicar al menos retentionMs o cleanupPolicy")
    public boolean isAlgunCampoPresente() {
        return retentionMs != null || (cleanupPolicy != null && !cleanupPolicy.isBlank());
    }
}
