package ir.iau.library.service;
import org.springframework.stereotype.Service;
import java.util.Map;
@Service
public class NoopPaymentGateway implements PaymentGateway {
    @Override public Map<String, Object> createPayment(String provider, long amount, String callbackUrl, String description) {
        return Map.of("status","DISABLED","provider",provider,"amount",amount,"message","Payment provider not configured");
    }
    @Override public boolean verify(String provider, Map<String, String> params) { return false; }
}
