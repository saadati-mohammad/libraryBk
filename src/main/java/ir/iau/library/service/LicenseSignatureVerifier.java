package ir.iau.library.service;

import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;

/**
 * Verifies signed license payloads (Ed25519 public key configured by deployment).
 * License file format (JSON/string payload + base64 signature) is validated here.
 */
@Component
public class LicenseSignatureVerifier {

    public boolean verifyEd25519(String payload, String base64Signature, String base64PublicKey) {
        try {
            if (payload == null || base64Signature == null || base64PublicKey == null) return false;
            byte[] pubBytes = Base64.getDecoder().decode(base64PublicKey);
            PublicKey publicKey = KeyFactory.getInstance("Ed25519").generatePublic(new X509EncodedKeySpec(pubBytes));
            Signature sig = Signature.getInstance("Ed25519");
            sig.initVerify(publicKey);
            sig.update(payload.getBytes(StandardCharsets.UTF_8));
            return sig.verify(Base64.getDecoder().decode(base64Signature));
        } catch (Exception e) {
            return false;
        }
    }
}
