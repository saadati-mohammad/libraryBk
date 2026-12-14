
package ir.iau.library.service;

import org.springframework.stereotype.Service;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;

@Service
public class TotpService {
    private static final String HMAC_ALGO = "HmacSHA1";
    private static final int STEP_SECONDS = 30;
    private static final int DIGITS = 6;

    public String generateSecret() {
        byte[] bytes = new byte[20];
        new SecureRandom().nextBytes(bytes);
        return Base64.getEncoder().withoutPadding().encodeToString(bytes);
    }

    public boolean verify(String base64Secret, String code) {
        if (code == null || !code.matches("\\d{6}")) return false;
        long now = Instant.now().getEpochSecond() / STEP_SECONDS;
        for (long i = -1; i <= 1; i++) {
            if (generate(base64Secret, now + i).equals(code)) return true;
        }
        return false;
    }

    public String currentCode(String base64Secret) {
        long now = Instant.now().getEpochSecond() / STEP_SECONDS;
        return generate(base64Secret, now);
    }

    private String generate(String base64Secret, long counter) {
        try {
            byte[] key = Base64.getDecoder().decode(base64Secret);
            byte[] data = ByteBuffer.allocate(8).putLong(counter).array();
            Mac mac = Mac.getInstance(HMAC_ALGO);
            mac.init(new SecretKeySpec(key, HMAC_ALGO));
            byte[] hash = mac.doFinal(data);
            int offset = hash[hash.length - 1] & 0xf;
            int binary = ((hash[offset] & 0x7f) << 24) | ((hash[offset + 1] & 0xff) << 16)
                    | ((hash[offset + 2] & 0xff) << 8) | (hash[offset + 3] & 0xff);
            int otp = binary % (int) Math.pow(10, DIGITS);
            return String.format("%0" + DIGITS + "d", otp);
        } catch (Exception e) {
            throw new IllegalStateException("TOTP generation failed", e);
        }
    }
}
