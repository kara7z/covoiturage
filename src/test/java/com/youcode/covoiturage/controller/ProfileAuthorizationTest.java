package com.youcode.covoiturage.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

import java.time.LocalDateTime;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

@SpringBootTest(properties = {
    "app.seed.enabled=false",
    "spring.datasource.url=jdbc:h2:mem:profile-authorization;MODE=PostgreSQL;DB_CLOSE_DELAY=-1"
})
@AutoConfigureMockMvc
class ProfileAuthorizationTest {

  private static final String PASSWORD = "profile-access-test-password";
  private static final Pattern ID_PATTERN = Pattern.compile("\"id\"\\s*:\\s*(\\d+)");

  @Autowired
  private MockMvc mvc;

  private Profile driver;
  private Profile otherDriver;
  private Profile passenger;
  private Profile otherPassenger;

  @BeforeEach
  void registerProfiles() throws Exception {
    String suffix = UUID.randomUUID().toString();
    driver = registerDriver("driver-" + suffix + "@example.com");
    otherDriver = registerDriver("other-driver-" + suffix + "@example.com");
    passenger = registerPassenger("passenger-" + suffix + "@example.com");
    otherPassenger = registerPassenger("other-passenger-" + suffix + "@example.com");
  }

  @Test
  void bothRolesCanBrowseAndSearchProfiles() throws Exception {
    for (Profile actor : new Profile[] { driver, passenger }) {
      mvc.perform(get("/api/drivers").with(credentials(actor))).andExpect(status().isOk());
      mvc.perform(get("/api/drivers/search").param("query", "Driver").with(credentials(actor)))
          .andExpect(status().isOk());
      mvc.perform(get("/api/passengers").with(credentials(actor))).andExpect(status().isOk());
      mvc.perform(get("/api/passengers/search").param("email", passenger.email()).with(credentials(actor)))
          .andExpect(status().isOk());
    }
  }

  @Test
  void profileEditsAndDeletesRequireTheMatchingAuthenticatedOwner() throws Exception {
    mvc.perform(put("/api/drivers/{id}", driver.id())
            .with(credentials(driver))
            .contentType(MediaType.APPLICATION_JSON)
            .content(driverBody(driver.email(), "LIC-" + driver.id())))
        .andExpect(status().isOk());
    mvc.perform(put("/api/drivers/{id}", otherDriver.id())
            .with(credentials(driver))
            .contentType(MediaType.APPLICATION_JSON)
            .content(driverBody(otherDriver.email(), "LIC-" + otherDriver.id())))
        .andExpect(status().isForbidden());
    mvc.perform(put("/api/drivers/{id}", driver.id())
            .with(credentials(passenger))
            .contentType(MediaType.APPLICATION_JSON)
            .content(driverBody(driver.email(), "LIC-" + driver.id())))
        .andExpect(status().isForbidden());
    mvc.perform(delete("/api/drivers/{id}", otherDriver.id()).with(credentials(driver)))
        .andExpect(status().isForbidden());

    mvc.perform(put("/api/passengers/{id}", passenger.id())
            .with(credentials(passenger))
            .contentType(MediaType.APPLICATION_JSON)
            .content(passengerBody(passenger.email())))
        .andExpect(status().isOk());
    mvc.perform(put("/api/passengers/{id}", otherPassenger.id())
            .with(credentials(passenger))
            .contentType(MediaType.APPLICATION_JSON)
            .content(passengerBody(otherPassenger.email())))
        .andExpect(status().isForbidden());
    mvc.perform(delete("/api/passengers/{id}", otherPassenger.id()).with(credentials(passenger)))
        .andExpect(status().isForbidden());
  }

  @Test
  void passengerReservationHistoryUsesAuthenticatedIdentityInsteadOfRequestParameters() throws Exception {
    mvc.perform(get("/api/passengers/{id}/reservations", passenger.id())
            .param("requestingPassengerId", passenger.id().toString())
            .with(credentials(passenger)))
        .andExpect(status().isOk());
    mvc.perform(get("/api/passengers/{id}/reservations", otherPassenger.id())
            .param("requestingPassengerId", otherPassenger.id().toString())
            .with(credentials(passenger)))
        .andExpect(status().isForbidden());
    mvc.perform(get("/api/passengers/{id}/reservations", passenger.id()).with(credentials(driver)))
        .andExpect(status().isForbidden());
  }

  @Test
  void onlyTheOwningDriverCanManageVehiclesAndVehicleMustMatchRouteOwner() throws Exception {
    long driverVehicleId = createVehicle(driver);
    long otherDriverVehicleId = createVehicle(otherDriver);

    mvc.perform(get("/api/drivers/{driverId}/vehicles", driver.id()).with(credentials(driver)))
        .andExpect(status().isOk());
    mvc.perform(get("/api/drivers/{driverId}/vehicles/{id}", driver.id(), driverVehicleId)
            .with(credentials(driver)))
        .andExpect(status().isOk());
    mvc.perform(put("/api/drivers/{driverId}/vehicles/{id}", driver.id(), driverVehicleId)
            .with(credentials(driver))
            .contentType(MediaType.APPLICATION_JSON)
            .content(vehicleBody(driver.id(), "CAR-" + driver.id())))
        .andExpect(status().isOk());

    mvc.perform(get("/api/drivers/{driverId}/vehicles", driver.id()).with(credentials(passenger)))
        .andExpect(status().isForbidden());
    mvc.perform(post("/api/drivers/{driverId}/vehicles", driver.id())
            .with(credentials(passenger))
            .contentType(MediaType.APPLICATION_JSON)
            .content(vehicleBody(driver.id(), "PASSENGER-CAR")))
        .andExpect(status().isForbidden());
    mvc.perform(get("/api/drivers/{driverId}/vehicles", otherDriver.id()).with(credentials(driver)))
        .andExpect(status().isForbidden());
    mvc.perform(get("/api/drivers/{driverId}/vehicles/{id}", driver.id(), otherDriverVehicleId)
            .with(credentials(driver)))
        .andExpect(status().isForbidden());
    mvc.perform(put("/api/drivers/{driverId}/vehicles/{id}", driver.id(), otherDriverVehicleId)
            .with(credentials(driver))
            .contentType(MediaType.APPLICATION_JSON)
            .content(vehicleBody(driver.id(), "ROUTE-MISMATCH-" + driver.id())))
        .andExpect(status().isForbidden());
    mvc.perform(put("/api/drivers/{driverId}/vehicles/{id}", otherDriver.id(), otherDriverVehicleId)
            .with(credentials(driver))
            .contentType(MediaType.APPLICATION_JSON)
            .content(vehicleBody(otherDriver.id(), "OTHER-CAR")))
        .andExpect(status().isForbidden());
    mvc.perform(delete("/api/drivers/{driverId}/vehicles/{id}", otherDriver.id(), otherDriverVehicleId)
            .with(credentials(driver)))
        .andExpect(status().isForbidden());
    mvc.perform(delete("/api/drivers/{driverId}/vehicles/{id}", driver.id(), driverVehicleId)
            .with(credentials(driver)))
        .andExpect(status().isNoContent());
  }

  @Test
  void tripAndReservationActionsRequireTheMatchingAuthenticatedRoleAndOwner() throws Exception {
    long driverVehicleId = createVehicle(driver);
    long otherDriverVehicleId = createVehicle(otherDriver);
    long driverTripId = createTrip(driver, driverVehicleId);
    long otherDriverTripId = createTrip(otherDriver, otherDriverVehicleId);
    createReservation(passenger, driverTripId);
    createReservation(otherPassenger, otherDriverTripId);

    mvc.perform(post("/api/trips")
            .with(credentials(driver))
            .contentType(MediaType.APPLICATION_JSON)
            .content(tripBody(driver.id(), driverVehicleId)))
        .andExpect(status().isCreated());

    mvc.perform(post("/api/trips")
            .with(credentials(passenger))
            .contentType(MediaType.APPLICATION_JSON)
            .content(tripBody(driver.id(), driverVehicleId)))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.title").value("FORBIDDEN"))
        .andExpect(jsonPath("$.type").value("https://api.covoiturage.local/problems/FORBIDDEN"))
        .andExpect(jsonPath("$.detail").isNotEmpty())
        .andExpect(jsonPath("$.instance").value("/api/trips"));

    mvc.perform(post("/api/reservations")
            .with(credentials(passenger))
            .contentType(MediaType.APPLICATION_JSON)
            .content(reservationBody(passenger.id(), otherDriverTripId)))
        .andExpect(status().isCreated());

    mvc.perform(post("/api/reservations")
            .with(credentials(driver))
            .contentType(MediaType.APPLICATION_JSON)
            .content(reservationBody(passenger.id(), otherDriverTripId)))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.title").value("FORBIDDEN"))
        .andExpect(jsonPath("$.type").value("https://api.covoiturage.local/problems/FORBIDDEN"))
        .andExpect(jsonPath("$.detail").isNotEmpty())
        .andExpect(jsonPath("$.instance").value("/api/reservations"));

    mvc.perform(get("/api/passengers/{id}/reservations", passenger.id())
            .with(credentials(passenger)))
        .andExpect(status().isOk());
    mvc.perform(get("/api/passengers/{id}/reservations", otherPassenger.id())
            .with(credentials(passenger)))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.title").value("FORBIDDEN"))
        .andExpect(jsonPath("$.type").value("https://api.covoiturage.local/problems/FORBIDDEN"))
        .andExpect(jsonPath("$.detail").isNotEmpty())
        .andExpect(jsonPath("$.instance").value("/api/passengers/" + otherPassenger.id() + "/reservations"));

    mvc.perform(put("/api/drivers/{driverId}/vehicles/{id}", driver.id(), driverVehicleId)
            .with(credentials(driver))
            .contentType(MediaType.APPLICATION_JSON)
            .content(vehicleBody(driver.id(), "OWNED-CAR-" + driver.id())))
        .andExpect(status().isOk());
    mvc.perform(put("/api/drivers/{driverId}/vehicles/{id}", driver.id(), otherDriverVehicleId)
            .with(credentials(driver))
            .contentType(MediaType.APPLICATION_JSON)
            .content(vehicleBody(driver.id(), "OTHER-OWNED-CAR")))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.title").value("FORBIDDEN"))
        .andExpect(jsonPath("$.type").value("https://api.covoiturage.local/problems/FORBIDDEN"))
        .andExpect(jsonPath("$.detail").isNotEmpty())
        .andExpect(jsonPath("$.instance").value("/api/drivers/" + driver.id() + "/vehicles/" + otherDriverVehicleId));

    mvc.perform(get("/api/passengers"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.title").value("UNAUTHORIZED"))
        .andExpect(jsonPath("$.type").value("https://api.covoiturage.local/problems/UNAUTHORIZED"))
        .andExpect(jsonPath("$.detail").isNotEmpty())
        .andExpect(jsonPath("$.instance").value("/api/passengers"));
  }

  private Profile registerDriver(String email) throws Exception {
    String body = """
        {"firstName":"Test","lastName":"Driver","email":"%s","phone":"0600000000",
         "licenseNumber":"LIC-%s","password":"%s"}
        """.formatted(email, UUID.randomUUID(), PASSWORD);
    return register("/api/auth/register/driver", body, email, "DRIVER");
  }

  private Profile registerPassenger(String email) throws Exception {
    String body = """
        {"firstName":"Test","lastName":"Passenger","email":"%s","phone":"0600000000",
         "password":"%s"}
        """.formatted(email, PASSWORD);
    return register("/api/auth/register/passenger", body, email, "PASSENGER");
  }

  private Profile register(String path, String body, String email, String role) throws Exception {
    MvcResult result = mvc.perform(post(path)
            .contentType(MediaType.APPLICATION_JSON)
            .content(body))
        .andExpect(status().isCreated())
        .andReturn();
    return new Profile(extractId(result), email, role);
  }

  private long createVehicle(Profile owner) throws Exception {
    MvcResult result = mvc.perform(post("/api/drivers/{driverId}/vehicles", owner.id())
            .with(credentials(owner))
            .contentType(MediaType.APPLICATION_JSON)
            .content(vehicleBody(owner.id(), "CAR-" + owner.id())))
        .andExpect(status().isCreated())
        .andReturn();
    return extractId(result);
  }

  private long createTrip(Profile owner, long vehicleId) throws Exception {
    MvcResult result = mvc.perform(post("/api/trips")
            .with(credentials(owner))
            .contentType(MediaType.APPLICATION_JSON)
            .content(tripBody(owner.id(), vehicleId)))
        .andExpect(status().isCreated())
        .andReturn();
    return extractId(result);
  }

  private void createReservation(Profile owner, long tripId) throws Exception {
    mvc.perform(post("/api/reservations")
            .with(credentials(owner))
            .contentType(MediaType.APPLICATION_JSON)
            .content(reservationBody(owner.id(), tripId)))
        .andExpect(status().isCreated());
  }

  private long extractId(MvcResult result) throws Exception {
    Matcher matcher = ID_PATTERN.matcher(result.getResponse().getContentAsString());
    if (!matcher.find()) {
      throw new AssertionError("Response did not contain an id");
    }
    return Long.parseLong(matcher.group(1));
  }

  private String driverBody(String email, String licenseNumber) {
    return """
        {"firstName":"Updated","lastName":"Driver","email":"%s","phone":"0600000000",
         "licenseNumber":"%s"}
        """.formatted(email, licenseNumber);
  }

  private String passengerBody(String email) {
    return """
        {"firstName":"Updated","lastName":"Passenger","email":"%s","phone":"0600000000"}
        """.formatted(email);
  }

  private String vehicleBody(Long driverId, String licensePlate) {
    return """
        {"brand":"Test","model":"Car","licensePlate":"%s","color":"Blue",
         "passengerCapacity":4,"driverId":%d}
        """.formatted(licensePlate, driverId);
  }

  private String tripBody(Long driverId, Long vehicleId) {
    LocalDateTime departure = LocalDateTime.now().plusDays(2).withHour(10).withMinute(0)
        .withSecond(0).withNano(0);
    return """
        {"driverId":%d,"vehicleId":%d,"offeredSeats":3,"stopPoints":[
          {"city":"Rabat","passingTime":"%s","priceFromDeparture":0},
          {"city":"Marrakech","passingTime":"%s","priceFromDeparture":120}
        ]}
        """.formatted(driverId, vehicleId, departure, departure.plusHours(4));
  }

  private String reservationBody(Long passengerId, Long tripId) {
    return """
        {"passengerId":%d,"tripId":%d,"boardingPoint":"Rabat","dropOffPoint":"Marrakech",
         "numberOfSeats":1,"totalAmount":120,"reservationDate":"%s","status":"CONFIRMED"}
        """.formatted(passengerId, tripId, LocalDateTime.now().withNano(0));
  }

  private RequestPostProcessor credentials(Profile profile) {
    return user(profile.email()).roles(profile.role());
  }

  private record Profile(Long id, String email, String role) {
  }
}
