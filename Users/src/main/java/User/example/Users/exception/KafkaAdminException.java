package User.example.Users.exception;

// Señala que una operación de administración de Kafka (crear/listar/modificar/eliminar
// tópicos o inspeccionar consumer groups) falló por una causa de infraestructura
// (broker no disponible, timeout del AdminClient) y no por un error de la petición.
public class KafkaAdminException extends RuntimeException {

    public KafkaAdminException(String message) {
        super(message);
    }

    public KafkaAdminException(String message, Throwable cause) {
        super(message, cause);
    }
}
