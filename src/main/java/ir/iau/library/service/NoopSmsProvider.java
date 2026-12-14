package ir.iau.library.service;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
@Service @Slf4j
public class NoopSmsProvider implements SmsProvider {
    @Override public void send(String to, String message) { log.info("SMS provider not configured. to={} msg={}", to, message); }
}
