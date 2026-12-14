package ir.iau.library.service;

import ir.iau.library.entity.Notification;
import ir.iau.library.repository.NotificationRepository;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock private NotificationRepository repository;
    @InjectMocks private NotificationService service;

    @Test
    void create_setsDefaults() {
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        Notification n = Notification.builder().recipientUsername("user1").type("INFO").title("Hi").build();

        Notification saved = service.create(n);

        assertThat(saved.isReadFlag()).isFalse();
        assertThat(saved.getCreatedAt()).isNotNull();
    }

    @Test
    void markRead_setsReadAt() {
        Notification n = Notification.builder().id(1L).recipientUsername("u").type("T").title("t").readFlag(false).createdAt(Instant.now()).build();
        when(repository.findById(1L)).thenReturn(Optional.of(n));
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Notification saved = service.markRead(1L);

        assertThat(saved.isReadFlag()).isTrue();
        assertThat(saved.getReadAt()).isNotNull();
    }

    @Test
    void markRead_missingThrows() {
        when(repository.findById(7L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.markRead(7L)).isInstanceOf(EntityNotFoundException.class);
    }

    @Test
    void notify_createsNotification() {
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        service.notify("alice", "LOAN", "Title", "Body", "LOAN", 5L);
        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue().getRecipientUsername()).isEqualTo("alice");
        assertThat(captor.getValue().getRelatedEntityId()).isEqualTo(5L);
    }
}
