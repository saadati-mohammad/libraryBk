package ir.iau.library.service;

import ir.iau.library.entity.AuditEvent;
import ir.iau.library.repository.AuditEventRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuditEventServiceTest {

    @Mock private AuditEventRepository repository;
    @Spy private ObjectMapper objectMapper = new ObjectMapper();
    @InjectMocks private AuditEventService service;

    @Test
    void record_setsTimestampAndPersists() {
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.record("admin", "CREATE", "BOOK", "1", Map.of("title", "Dune"));

        ArgumentCaptor<AuditEvent> captor = ArgumentCaptor.forClass(AuditEvent.class);
        verify(repository).save(captor.capture());
        AuditEvent saved = captor.getValue();
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getActorUsername()).isEqualTo("admin");
        assertThat(saved.getAction()).isEqualTo("CREATE");
        assertThat(saved.getEntityType()).isEqualTo("BOOK");
        assertThat(saved.getEntityId()).isEqualTo("1");
        assertThat(saved.getDetailJson()).contains("Dune");
    }

    @Test
    void recordSafe_swallowFailures() {
        when(repository.save(any())).thenThrow(new RuntimeException("db down"));
        assertThatCode(() -> service.recordSafe("a", "X", "Y", "1", Map.of()))
                .doesNotThrowAnyException();
    }
}
