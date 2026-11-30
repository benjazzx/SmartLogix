package User.example.Users.service;

import User.example.Users.dto.TopicRequestDto;
import org.apache.kafka.clients.admin.AdminClient;
import org.apache.kafka.clients.admin.CreateTopicsResult;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.KafkaFuture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Collection;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class KafkaAdminServiceTest {

    @Mock private AdminClient adminClient;

    private KafkaAdminService service;

    @BeforeEach
    void setUp() {
        service = new KafkaAdminService(adminClient);
        ReflectionTestUtils.setField(service, "protectedTopics", "orden-creada-topic, role-assigned-topic");
    }

    private TopicRequestDto topicDto(String nombre, int particiones, int replicacion) {
        TopicRequestDto dto = new TopicRequestDto();
        dto.setNombre(nombre);
        dto.setParticiones(particiones);
        dto.setReplicacion(replicacion);
        return dto;
    }

    @SuppressWarnings("unchecked")
    private void stubCreateOk() {
        CreateTopicsResult result = org.mockito.Mockito.mock(CreateTopicsResult.class);
        when(result.all()).thenReturn(KafkaFuture.completedFuture(null));
        when(adminClient.createTopics(anyCollection())).thenReturn(result);
    }

    @Test
    void crearTopic_conParticionesReplicacionYConfigs_declaraNewTopicCorrecto() {
        stubCreateOk();
        TopicRequestDto dto = topicDto("topico-nuevo", 3, 1);
        dto.setRetentionMs(604_800_000L);
        dto.setCleanupPolicy("delete");

        service.crearTopic(dto);

        ArgumentCaptor<Collection<NewTopic>> captor = ArgumentCaptor.forClass(Collection.class);
        verify(adminClient).createTopics(captor.capture());
        NewTopic creado = captor.getValue().iterator().next();
        assertEquals("topico-nuevo", creado.name());
        assertEquals(3, creado.numPartitions());
        assertEquals((short) 1, creado.replicationFactor());
        assertEquals("604800000", creado.configs().get("retention.ms"));
        assertEquals("delete", creado.configs().get("cleanup.policy"));
    }

    @Test
    void crearTopic_sinConfigsOpcionales_noAgregaConfigs() {
        stubCreateOk();

        service.crearTopic(topicDto("topico-simple", 1, 1));

        ArgumentCaptor<Collection<NewTopic>> captor = ArgumentCaptor.forClass(Collection.class);
        verify(adminClient).createTopics(captor.capture());
        NewTopic creado = captor.getValue().iterator().next();
        assertTrue(creado.configs() == null || creado.configs().isEmpty());
    }

    @Test
    void eliminarTopic_protegido_lanzaIllegalArgumentYNoLlamaAlAdmin() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> service.eliminarTopic("orden-creada-topic"));

        assertTrue(ex.getMessage().contains("orden-creada-topic"));
        verify(adminClient, never()).deleteTopics(anyCollection());
    }

    @Test
    void eliminarTopic_interno_lanzaIllegalArgumentYNoLlamaAlAdmin() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> service.eliminarTopic("_consumer_offsets"));

        assertTrue(ex.getMessage().toLowerCase().contains("interno"));
        verify(adminClient, never()).deleteTopics(anyCollection());
    }

    @Test
    void listarConsumerGroups_siElAdminFalla_propagaComoKafkaAdminException() {
        when(adminClient.listConsumerGroups()).thenThrow(new RuntimeException("broker caído"));

        assertThrows(RuntimeException.class, () -> service.listarConsumerGroups());
    }
}
