package com.youcode.covoiturage.service;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.youcode.covoiturage.entity.UserAccount;
import com.youcode.covoiturage.enums.UserRole;

import tools.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AccessTokenService {

  private static final String HMAC_ALGORITHM = "HmacSHA256";
  private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();
  private static final Base64.Decoder DECODER = Base64.getUrlDecoder();

  private final ObjectMapper objectMapper;

  @Value("${app.auth.jwt-secret:local-development-only-change-this-secret-32-bytes-minimum}")
  private String secret;

  @Value("${app.auth.access-token-expiration-ms:900000}")
  private long expirationMs;

  public String create(UserAccount account) {
    try {
      Instant now = Instant.now();
      Map<String, Object> header = Map.of("alg", "HS256", "typ", "JWT");
      Map<String, Object> claims = new HashMap<>();
      claims.put("sub", account.getEmail());
      claims.put("role", account.getRole().name());
      claims.put("jti", UUID.randomUUID().toString());
      claims.put("iat", now.getEpochSecond());
      claims.put("exp", now.plusMillis(expirationMs).getEpochSecond());
      String content = ENCODER.encodeToString(objectMapper.writeValueAsBytes(header)) + "."
          + ENCODER.encodeToString(objectMapper.writeValueAsBytes(claims));
      return content + "." + ENCODER.encodeToString(sign(content));
    } catch (GeneralSecurityException exception) {
      throw new IllegalStateException("Could not create access token", exception);
    }
  }

  public AccessIdentity read(String token) {
    try {
      String[] parts = token.split("\\.", -1);
      if (parts.length != 3) {
        throw new IllegalArgumentException("Invalid access token");
      }

      String content = parts[0] + "." + parts[1];
      byte[] suppliedSignature = DECODER.decode(parts[2]);
      if (!MessageDigest.isEqual(sign(content), suppliedSignature)) {
        throw new IllegalArgumentException("Invalid access token signature");
      }

      Map<?, ?> header = objectMapper.readValue(DECODER.decode(parts[0]), Map.class);
      Map<?, ?> claims = objectMapper.readValue(DECODER.decode(parts[1]), Map.class);
      if (!"HS256".equals(header.get("alg"))
          || !(claims.get("sub") instanceof String email)
          || !(claims.get("role") instanceof String role)
          || !(claims.get("exp") instanceof Number expiresAt)
          || expiresAt.longValue() <= Instant.now().getEpochSecond()) {
        throw new IllegalArgumentException("Expired or invalid access token");
      }
      return new AccessIdentity(email, UserRole.valueOf(role));
    } catch (Exception exception) {
      throw new IllegalArgumentException("Invalid access token", exception);
    }
  }

  public long getExpirationSeconds() {
    return expirationMs / 1000;
  }

  private byte[] sign(String content) throws GeneralSecurityException {
    Mac mac = Mac.getInstance(HMAC_ALGORITHM);
    mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), HMAC_ALGORITHM));
    return mac.doFinal(content.getBytes(StandardCharsets.US_ASCII));
  }

  public record AccessIdentity(String email, UserRole role) {
  }
}
