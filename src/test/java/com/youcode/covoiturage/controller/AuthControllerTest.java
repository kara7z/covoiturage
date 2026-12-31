package com.youcode.covoiturage.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultMatcher;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.HexFormat;

import javax.crypto.SecretKey;

import com.youcode.covoiturage.entity.UserAccount;
import com.youcode.covoiturage.entity.RefreshToken;
import com.youcode.covoiturage.enums.UserRole;
import com.youcode.covoiturage.repository.PassengerRepository;
import com.youcode.covoiturage.repository.UserAccountRepository;
import com.youcode.covoiturage.repository.RefreshTokenRepository;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

@SpringBootTest(properties = {
    "app.seed.enabled=false",
    "spring.datasource.url=jdbc:h2:mem:registration;MODE=PostgreSQL;DB_CLOSE_DELAY=-1"
})
@AutoConfigureMockMvc
class AuthControllerTest {

  private static final String PASSWORD = "signup-test-password";
  private static final String DRIVER_SIGNUP = "/api/auth/register/driver";
  private static final String PASSENGER_SIGNUP = "/api/auth/register/passenger";

  @Autowired
  private MockMvc mvc;

  @Autowired
  private UserAccountRepository accounts;

  @Autowired
  private RefreshTokenRepository refreshTokens;

  @Autowired
  private PassengerRepository passengers;

  @Autowired
  private PasswordEncoder passwordEncoder;

  @Value("${app.auth.jwt-secret}")
  private String signingSecret;

  @Test
  void registersBothProfilesAnonymouslyWithRolesAssignedByRoute() throws Exception {
    String driverEmail = "signup-driver@example.com";
    String passengerEmail = "signup-passenger@example.com";

    mvc.perform(post(DRIVER_SIGNUP).contentType(MediaType.APPLICATION_JSON).content(driver(driverEmail)))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.id").isNumber())
        .andExpect(jsonPath("$.password").doesNotExist())
        .andExpect(jsonPath("$.passwordHash").doesNotExist());
    mvc.perform(post(PASSENGER_SIGNUP).contentType(MediaType.APPLICATION_JSON).content(passenger(passengerEmail)))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.id").isNumber())
        .andExpect(jsonPath("$.password").doesNotExist())
        .andExpect(jsonPath("$.passwordHash").doesNotExist());

    assertAccount(driverEmail, UserRole.DRIVER);
    assertAccount(passengerEmail, UserRole.PASSENGER);
    mvc.perform(get("/api/drivers").headers(credentials(driverEmail))).andExpect(status().isOk());
    mvc.perform(get("/api/passengers").headers(credentials(passengerEmail))).andExpect(status().isOk());
  }

  @Test
  void loginRefreshAndLogoutRotateAndRevokeRefreshTokens() throws Exception {
    String email = "token-lifecycle@example.com";
    mvc.perform(post(PASSENGER_SIGNUP).contentType(MediaType.APPLICATION_JSON).content(passenger(email)))
        .andExpect(status().isCreated());

    String initialResponse = mvc.perform(post("/api/auth/login")
        .contentType(MediaType.APPLICATION_JSON)
        .content(login(email)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.tokenType").value("Bearer"))
        .andExpect(jsonPath("$.accessToken").isNotEmpty())
        .andExpect(jsonPath("$.refreshToken").isNotEmpty())
        .andReturn().getResponse().getContentAsString();
    String initialRefreshToken = com.jayway.jsonpath.JsonPath.read(initialResponse, "$.refreshToken");
    String initialAccessToken = com.jayway.jsonpath.JsonPath.read(initialResponse, "$.accessToken");
    assertThat(refreshTokens.findAll()).anySatisfy(token ->
        assertThat(token.getTokenHash()).isEqualTo(hash(initialRefreshToken)));

    mvc.perform(get("/api/passengers").header(HttpHeaders.AUTHORIZATION, "Bearer " + initialAccessToken))
        .andExpect(status().isOk());
    mvc.perform(get("/api/passengers").header(HttpHeaders.AUTHORIZATION, "Bearer " + initialRefreshToken))
        .andExpect(unauthorized("/api/passengers"));

    String rotatedResponse = mvc.perform(post("/api/auth/refresh")
        .contentType(MediaType.APPLICATION_JSON)
        .content(refresh(initialRefreshToken)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.tokenType").value("Bearer"))
        .andExpect(jsonPath("$.accessToken").isNotEmpty())
        .andExpect(jsonPath("$.refreshToken").isNotEmpty())
        .andReturn().getResponse().getContentAsString();
    String rotatedRefreshToken = com.jayway.jsonpath.JsonPath.read(rotatedResponse, "$.refreshToken");
    String rotatedAccessToken = com.jayway.jsonpath.JsonPath.read(rotatedResponse, "$.accessToken");
    assertThat(rotatedRefreshToken).isNotEqualTo(initialRefreshToken);
    assertThat(rotatedAccessToken).isNotEqualTo(initialAccessToken);
    mvc.perform(get("/api/passengers").header(HttpHeaders.AUTHORIZATION, "Bearer " + rotatedAccessToken))
        .andExpect(status().isOk());
    mvc.perform(post("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON)
        .content(refresh(initialRefreshToken))).andExpect(unauthorized("/api/auth/refresh"));

    mvc.perform(post("/api/auth/logout").contentType(MediaType.APPLICATION_JSON)
        .content(refresh(rotatedRefreshToken))).andExpect(status().isNoContent());
    mvc.perform(post("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON)
        .content(refresh(rotatedRefreshToken))).andExpect(unauthorized("/api/auth/refresh"));
  }

  @Test
  void rejectsWrongPasswordAndExpiredRefreshTokens() throws Exception {
    String email = "expired-refresh@example.com";
    mvc.perform(post(PASSENGER_SIGNUP).contentType(MediaType.APPLICATION_JSON).content(passenger(email)))
        .andExpect(status().isCreated());

    mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
        .content(login(email).replace(PASSWORD, "incorrect-password")))
        .andExpect(unauthorized("/api/auth/login"));

    String expiredToken = "expired-refresh-token";
    UserAccount account = accounts.findByEmail(email).orElseThrow();
    refreshTokens.save(new RefreshToken(hash(expiredToken), account, Instant.now().minusSeconds(1)));
    mvc.perform(post("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON)
        .content(refresh(expiredToken))).andExpect(unauthorized("/api/auth/refresh"));
    mvc.perform(post("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON)
        .content(refresh("unknown-refresh-token"))).andExpect(unauthorized("/api/auth/refresh"));
  }

  @ParameterizedTest
  @CsvSource({
      "GET, /api/drivers",
      "GET, /api/drivers/1/vehicles",
      "GET, /api/passengers",
      "GET, /api/passengers/1/reservations",
      "GET, /api/trips/search",
      "GET, /api/trips/1",
      "POST, /api/trips",
      "POST, /api/trajets",
      "GET, /api/trajets/1",
      "GET, /api/reservations/1",
      "POST, /api/reservations",
      "GET, /api/auth/login",
      "POST, /api/auth/not-allowlisted"
  })
  void routesOutsideThePublicAllowlistRequireAuthentication(String method, String path) throws Exception {
    mvc.perform(request(HttpMethod.valueOf(method), path)).andExpect(unauthorized(path));
  }

  @Test
  void publicTripListReturnsAnEmptyArrayWhenNoTripsExist() throws Exception {
    mvc.perform(get("/api/trajets"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$").isArray())
        .andExpect(jsonPath("$").isEmpty());
  }

  @Test
  void malformedTokensAndUnknownAccountsAreUnauthorized() throws Exception {
    mvc.perform(get("/api/passengers").header(HttpHeaders.AUTHORIZATION, "Bearer invalid-token"))
        .andExpect(unauthorized("/api/passengers"));

    mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
        .content(login("unknown@example.com")))
        .andExpect(unauthorized("/api/auth/login"));
  }

  @Test
  void expiredAccessTokenUsesStandardUnauthorizedResponse() throws Exception {
    String email = "expired-access@example.com";
    mvc.perform(post(PASSENGER_SIGNUP).contentType(MediaType.APPLICATION_JSON).content(passenger(email)))
        .andExpect(status().isCreated());
    SecretKey signingKey = Keys.hmacShaKeyFor(signingSecret.getBytes(StandardCharsets.UTF_8));
    Instant now = Instant.now();
    String validAccessToken = testAccessToken(email, now.plusSeconds(300), signingKey);
    String expiredAccessToken = testAccessToken(email, now.minusSeconds(60), signingKey);

    mvc.perform(get("/api/passengers").header(HttpHeaders.AUTHORIZATION, "Bearer " + validAccessToken))
        .andExpect(status().isOk());
    mvc.perform(get("/api/passengers").header(HttpHeaders.AUTHORIZATION, "Bearer " + expiredAccessToken))
        .andExpect(unauthorized("/api/passengers"));
  }

  @Test
  void accessTokenSignedWithADifferentKeyIsUnauthorized() throws Exception {
    String email = "wrong-signature@example.com";
    mvc.perform(post(PASSENGER_SIGNUP).contentType(MediaType.APPLICATION_JSON).content(passenger(email)))
        .andExpect(status().isCreated());
    String token = testAccessToken(email, Instant.now().plusSeconds(300), Jwts.SIG.HS256.key().build());

    mvc.perform(get("/api/passengers").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
        .andExpect(unauthorized("/api/passengers"));
  }

  @Test
  void forbiddenBusinessAccessUsesStandardJsonFieldsAndSafeMessage() throws Exception {
    String email = "forbidden-profile@example.com";
    String ownerEmail = "forbidden-profile-owner@example.com";
    mvc.perform(post(DRIVER_SIGNUP).contentType(MediaType.APPLICATION_JSON).content(driver(email)))
        .andExpect(status().isCreated());
    String profile = mvc.perform(post(DRIVER_SIGNUP).contentType(MediaType.APPLICATION_JSON)
            .content(driver(ownerEmail)))
        .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
    Number driverId = com.jayway.jsonpath.JsonPath.read(profile, "$.id");

    mvc.perform(put("/api/drivers/{id}", driverId.longValue())
        .headers(credentials(email))
        .contentType(MediaType.APPLICATION_JSON)
        .content("""
            {"firstName":"Test","lastName":"Driver","email":"forbidden-profile@example.com",
             "phone":"0600000000","licenseNumber":"LIC-forbidden-profile"}
            """))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.timestamp").isNotEmpty())
        .andExpect(jsonPath("$.code").value("FORBIDDEN"))
        .andExpect(jsonPath("$.type").value("https://api.covoiturage.local/problems/FORBIDDEN"))
        .andExpect(jsonPath("$.message").value("Access denied"))
        .andExpect(jsonPath("$.path").value("/api/drivers/" + driverId.longValue()));
  }

  @Test
  void disabledAccountsCannotUseExistingAccessOrRefreshTokens() throws Exception {
    String email = "disabled-account@example.com";
    mvc.perform(post(PASSENGER_SIGNUP).contentType(MediaType.APPLICATION_JSON).content(passenger(email)))
        .andExpect(status().isCreated());
    String tokenResponse = mvc.perform(post("/api/auth/login")
        .contentType(MediaType.APPLICATION_JSON).content(login(email)))
        .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    String accessToken = com.jayway.jsonpath.JsonPath.read(tokenResponse, "$.accessToken");
    String refreshToken = com.jayway.jsonpath.JsonPath.read(tokenResponse, "$.refreshToken");
    UserAccount account = accounts.findByEmail(email).orElseThrow();
    account.disable();
    accounts.save(account);

    mvc.perform(get("/api/passengers").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
        .andExpect(unauthorized("/api/passengers"));
    mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(login(email)))
        .andExpect(unauthorized("/api/auth/login"));
    mvc.perform(post("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON)
        .content(refresh(refreshToken)))
        .andExpect(unauthorized("/api/auth/refresh"));
  }

  @Test
  void onlyOneConcurrentRefreshRequestCanUseTheSameToken() throws Exception {
    String email = "concurrent-refresh@example.com";
    mvc.perform(post(PASSENGER_SIGNUP).contentType(MediaType.APPLICATION_JSON).content(passenger(email)))
        .andExpect(status().isCreated());
    String response = mvc.perform(post("/api/auth/login")
        .contentType(MediaType.APPLICATION_JSON).content(login(email)))
        .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    String refreshToken = com.jayway.jsonpath.JsonPath.read(response, "$.refreshToken");

    ExecutorService executor = Executors.newFixedThreadPool(2);
    CountDownLatch start = new CountDownLatch(1);
    try {
      Future<Integer> first = executor.submit(() -> refreshStatusWhenReleased(start, refreshToken));
      Future<Integer> second = executor.submit(() -> refreshStatusWhenReleased(start, refreshToken));
      start.countDown();

      int firstStatus = first.get();
      int secondStatus = second.get();
      assertThat(java.util.List.of(firstStatus, secondStatus))
          .containsExactlyInAnyOrder(200, 401);
    } finally {
      executor.shutdownNow();
    }
  }

  @Test
  void rejectsCrossRoleDuplicateWithoutCreatingASecondProfile() throws Exception {
    String email = "signup-duplicate@example.com";
    mvc.perform(post(DRIVER_SIGNUP).contentType(MediaType.APPLICATION_JSON).content(driver(email)))
        .andExpect(status().isCreated());

    mvc.perform(post(PASSENGER_SIGNUP).contentType(MediaType.APPLICATION_JSON).content(passenger(email)))
        .andExpect(status().isConflict());

    assertThat(passengers.findByEmail(email)).isEmpty();
    assertAccount(email, UserRole.DRIVER);
  }

  @Test
  void rejectsMissingFieldsAndInvalidPasswords() throws Exception {
    String email = "signup-invalid@example.com";
    mvc.perform(post(DRIVER_SIGNUP).contentType(MediaType.APPLICATION_JSON).content(passenger(email)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors.licenseNumber").exists());
    mvc.perform(post(PASSENGER_SIGNUP).contentType(MediaType.APPLICATION_JSON)
            .content(passenger(email).replace(PASSWORD, "short")))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors.password").exists());
    mvc.perform(post(PASSENGER_SIGNUP).contentType(MediaType.APPLICATION_JSON)
            .content(passenger(email).replace(PASSWORD, "😀".repeat(4))))
        .andExpect(status().isBadRequest());
    mvc.perform(post(PASSENGER_SIGNUP).contentType(MediaType.APPLICATION_JSON)
            .content(passenger(email).replace(PASSWORD, "é".repeat(37))))
        .andExpect(status().isBadRequest());

    assertThat(accounts.findByEmail(email)).isEmpty();
    assertThat(passengers.findByEmail(email)).isEmpty();
  }

  @Test
  void oldProfileCreationEndpointsRejectAuthenticatedRequests() throws Exception {
    String email = "signup-legacy@example.com";
    mvc.perform(post(PASSENGER_SIGNUP).contentType(MediaType.APPLICATION_JSON).content(passenger(email)))
        .andExpect(status().isCreated());

    mvc.perform(post("/api/drivers").headers(credentials(email)).contentType(MediaType.APPLICATION_JSON)
            .content(driver("old-driver@example.com")))
        .andExpect(status().isMethodNotAllowed());
    mvc.perform(post("/api/passengers").headers(credentials(email)).contentType(MediaType.APPLICATION_JSON)
            .content(passenger("old-passenger@example.com")))
        .andExpect(status().isMethodNotAllowed());
  }

  private void assertAccount(String email, UserRole role) {
    UserAccount account = accounts.findByEmail(email).orElseThrow();
    assertThat(account.getRole()).isEqualTo(role);
    assertThat(account.getPasswordHash()).isNotEqualTo(PASSWORD);
    assertThat(passwordEncoder.matches(PASSWORD, account.getPasswordHash())).isTrue();
  }

  private ResultMatcher unauthorized(String path) {
    return result -> {
      status().isUnauthorized().match(result);
      jsonPath("$.timestamp").isNotEmpty().match(result);
      jsonPath("$.code").value("UNAUTHORIZED").match(result);
      jsonPath("$.type").value("https://api.covoiturage.local/problems/UNAUTHORIZED").match(result);
      jsonPath("$.message").value("Authentication required").match(result);
      jsonPath("$.path").value(path).match(result);
    };
  }

  private String testAccessToken(String email, Instant expiresAt, SecretKey key) {
    return Jwts.builder()
        .subject(email)
        .claim("role", UserRole.PASSENGER.name())
        .expiration(Date.from(expiresAt))
        .signWith(key, Jwts.SIG.HS256)
        .compact();
  }

  private HttpHeaders credentials(String email) {
    HttpHeaders headers = new HttpHeaders();
    headers.setBearerAuth(accessToken(email));
    return headers;
  }

  private String accessToken(String email) {
    try {
      String response = mvc.perform(post("/api/auth/login")
          .contentType(MediaType.APPLICATION_JSON).content(login(email)))
          .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
      return com.jayway.jsonpath.JsonPath.read(response, "$.accessToken");
    } catch (Exception exception) {
      throw new IllegalStateException(exception);
    }
  }

  private int refreshStatusWhenReleased(CountDownLatch start, String refreshToken) throws Exception {
    start.await();
    return mvc.perform(post("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON)
        .content(refresh(refreshToken))).andReturn().getResponse().getStatus();
  }

  private String login(String email) {
    return """
        {"email":"%s","password":"%s"}
        """.formatted(email, PASSWORD);
  }

  private String refresh(String refreshToken) {
    return """
        {"refreshToken":"%s"}
        """.formatted(refreshToken);
  }

  private String hash(String token) {
    try {
      return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
          .digest(token.getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException exception) {
      throw new IllegalStateException(exception);
    }
  }

  private String driver(String email) {
    return """
        {"firstName":"Test","lastName":"Driver","email":"%s","phone":"0600000000",
         "licenseNumber":"LIC-%s","password":"%s","role":"PASSENGER"}
        """.formatted(email, email, PASSWORD);
  }

  private String passenger(String email) {
    return """
        {"firstName":"Test","lastName":"Passenger","email":"%s","phone":"0600000000",
         "password":"%s","role":"DRIVER"}
        """.formatted(email, PASSWORD);
  }
}
