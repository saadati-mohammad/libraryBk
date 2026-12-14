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
    void notify_setsDefaults() {
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Notification saved = service.notify("user1", "INFO", "Hi", "Body", "BOOK", 10L);

        assertThat(saved.getReadAt()).isNull();
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getRecipientUsername()).isEqualTo("user1");
    }

    @Test
    void markRead_setsReadAt() {
        Notification n = Notification.builder().id(1L).recipientUsername("u").type("T").title("t").createdAt(Instant.now()).build();
        when(repository.findById(1L)).thenReturn(Optional.of(n));
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Notification saved = service.markRead("u", 1L);

        assertThat(saved.getReadAt()).isNotNull();
    }

    @Test
    void markRead_missingThrows() {
        when(repository.findById(7L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.markRead("u", 7L)).isInstanceOf(EntityNotFoundException.class);
    }

    @Test
    void notifySafe_skipsBlankRecipient() {
        assertThatCode(() -> service.notifySafe("  ", "T", "t", "b", "E", 1L)).doesNotThrowAnyException();
        verify(repository, never()).save(any());
    }
}
