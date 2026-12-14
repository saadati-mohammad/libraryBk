package ir.iau.library.service;
import java.util.Map;
public interface PaymentGateway {
    Map<String, Object> createPayment(String provider, long amount, String callbackUrl, String description);
    boolean verify(String provider, Map<String, String> params);
}
