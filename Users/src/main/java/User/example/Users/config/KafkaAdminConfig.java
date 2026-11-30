package User.example.Users.config;

import org.apache.kafka.clients.admin.AdminClient;
import org.apache.kafka.clients.admin.AdminClientConfig;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.HashMap;
import java.util.Map;

// Cliente de administración de Kafka (AdminClient) para crear, listar, modificar y
// eliminar tópicos e inspeccionar consumer groups. Usa los mismos brokers que el
// binder de Spring Cloud Stream, así que respeta el override por entorno
// (SPRING_CLOUD_STREAM_KAFKA_BINDER_BROKERS en docker-compose).
@Configuration
public class KafkaAdminConfig {

    @Value("${spring.cloud.stream.kafka.binder.brokers:localhost:9092}")
    private String brokers;

    @Bean(destroyMethod = "close")
    public AdminClient kafkaAdminClient() {
        Map<String, Object> props = new HashMap<>();
        props.put(AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG, brokers);
        props.put(AdminClientConfig.REQUEST_TIMEOUT_MS_CONFIG, 10_000);
        props.put(AdminClientConfig.DEFAULT_API_TIMEOUT_MS_CONFIG, 15_000);
        return AdminClient.create(props);
    }
}
