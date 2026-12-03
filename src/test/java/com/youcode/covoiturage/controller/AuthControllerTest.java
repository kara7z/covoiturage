package com.youcode.covoiturage.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

import com.youcode.covoiturage.entity.UserAccount;
import com.youcode.covoiturage.enums.UserRole;
import com.youcode.covoiturage.repository.PassengerRepository;
import com.youcode.covoiturage.repository.UserAccountRepository;

@SpringBootTest(properties = {
    "app.seed.enabled=false",
    "spring.datasource.url=jdbc:h2:mem:registration;MODE=PostgreSQL;DB_CLOSE_DELAY=-1"
})
@AutoConfigureMockMvc
class AuthControllerTest {

  private static final String PASSWORD = "signup-test-password";
  private static final String DRIVER_SIGNUP = "/api/auth/register/conducteur";
  private static final String PASSENGER_SIGNUP = "/api/auth/register/passager";

  @Autowired
  private MockMvc mvc;

  @Autowired
  private UserAccountRepository accounts;

  @Autowired
  private PassengerRepository passengers;

  @Autowired
  private PasswordEncoder passwordEncoder;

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

    assertAccount(driverEmail, UserRole.CONDUCTEUR);
    assertAccount(passengerEmail, UserRole.PASSAGER);
    mvc.perform(get("/api/drivers").headers(credentials(driverEmail))).andExpect(status().isOk());
    mvc.perform(get("/api/passengers").headers(credentials(passengerEmail))).andExpect(status().isOk());
  }

  @Test
  void rejectsCrossRoleDuplicateWithoutCreatingASecondProfile() throws Exception {
    String email = "signup-duplicate@example.com";
    mvc.perform(post(DRIVER_SIGNUP).contentType(MediaType.APPLICATION_JSON).content(driver(email)))
        .andExpect(status().isCreated());

    mvc.perform(post(PASSENGER_SIGNUP).contentType(MediaType.APPLICATION_JSON).content(passenger(email)))
        .andExpect(status().isConflict());

    assertThat(passengers.findByEmail(email)).isEmpty();
    assertAccount(email, UserRole.CONDUCTEUR);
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

  private HttpHeaders credentials(String email) {
    HttpHeaders headers = new HttpHeaders();
    headers.setBasicAuth(email, PASSWORD);
    return headers;
  }

  private String driver(String email) {
    return """
        {"firstName":"Test","lastName":"Driver","email":"%s","phone":"0600000000",
         "licenseNumber":"LIC-%s","password":"%s","role":"PASSAGER"}
        """.formatted(email, email, PASSWORD);
  }

  private String passenger(String email) {
    return """
        {"firstName":"Test","lastName":"Passenger","email":"%s","phone":"0600000000",
         "password":"%s","role":"CONDUCTEUR"}
        """.formatted(email, PASSWORD);
  }
}
