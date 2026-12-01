package com.example.identity_service.config;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.GeneralSecurityException;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

@Component
public class RsaKeyLoader {

    public RSAPrivateKey loadPrivateKey(Resource resource) {
        try {
            PrivateKey key = KeyFactory.getInstance("RSA").generatePrivate(
                new PKCS8EncodedKeySpec(readPem(resource, "PRIVATE KEY"))
            );
            if (key instanceof RSAPrivateKey rsaKey) {
                return rsaKey;
            }
            throw new IllegalStateException("JWT private key is not an RSA key");
        } catch (IOException | GeneralSecurityException | IllegalArgumentException exception) {
            throw new IllegalStateException("Unable to load JWT RSA private key", exception);
        }
    }

    public RSAPublicKey loadPublicKey(Resource resource) {
        try {
            PublicKey key = KeyFactory.getInstance("RSA").generatePublic(
                new X509EncodedKeySpec(readPem(resource, "PUBLIC KEY"))
            );
            if (key instanceof RSAPublicKey rsaKey) {
                return rsaKey;
            }
            throw new IllegalStateException("JWT public key is not an RSA key");
        } catch (IOException | GeneralSecurityException | IllegalArgumentException exception) {
            throw new IllegalStateException("Unable to load JWT RSA public key", exception);
        }
    }

    private byte[] readPem(Resource resource, String keyType) throws IOException {
        String pem;
        try (InputStream inputStream = resource.getInputStream()) {
            pem = new String(inputStream.readAllBytes(), StandardCharsets.US_ASCII).trim();
        }
        String beginMarker = "-----BEGIN " + keyType + "-----";
        String endMarker = "-----END " + keyType + "-----";
        if (!pem.startsWith(beginMarker) || !pem.endsWith(endMarker)) {
            throw new IllegalArgumentException("JWT key must use PEM " + keyType + " format");
        }
        String encodedKey = pem.substring(beginMarker.length(), pem.length() - endMarker.length())
            .replaceAll("\\s", "");
        return Base64.getDecoder().decode(encodedKey);
    }
}
