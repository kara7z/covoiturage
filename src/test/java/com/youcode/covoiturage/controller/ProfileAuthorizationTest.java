package com.youcode.covoiturage.controller;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.jayway.jsonpath.JsonPath;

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
      mvc.perform(get("/api/drivers").headers(credentials(actor))).andExpect(status().isOk());
      mvc.perform(get("/api/drivers/search").param("query", "Driver").headers(credentials(actor)))
          .andExpect(status().isOk());
      mvc.perform(get("/api/passengers").headers(credentials(actor))).andExpect(status().isOk());
      mvc.perform(get("/api/passengers/search").param("email", passenger.email()).headers(credentials(actor)))
          .andExpect(status().isOk());
    }
  }

  @Test
  void profileEditsAndDeletesRequireTheMatchingAuthenticatedOwner() throws Exception {
    mvc.perform(put("/api/drivers/{id}", driver.id())
            .headers(credentials(driver))
            .contentType(MediaType.APPLICATION_JSON)
            .content(driverBody(driver.email(), "LIC-" + driver.id())))
        .andExpect(status().isOk());
    mvc.perform(put("/api/drivers/{id}", otherDriver.id())
            .headers(credentials(driver))
            .contentType(MediaType.APPLICATION_JSON)
            .content(driverBody(otherDriver.email(), "LIC-" + otherDriver.id())))
        .andExpect(status().isForbidden());
    mvc.perform(put("/api/drivers/{id}", driver.id())
            .headers(credentials(passenger))
            .contentType(MediaType.APPLICATION_JSON)
            .content(driverBody(driver.email(), "LIC-" + driver.id())))
        .andExpect(status().isForbidden());
    mvc.perform(delete("/api/drivers/{id}", otherDriver.id()).headers(credentials(driver)))
        .andExpect(status().isForbidden());

    mvc.perform(put("/api/passengers/{id}", passenger.id())
            .headers(credentials(passenger))
            .contentType(MediaType.APPLICATION_JSON)
            .content(passengerBody(passenger.email())))
        .andExpect(status().isOk());
    mvc.perform(put("/api/passengers/{id}", otherPassenger.id())
            .headers(credentials(passenger))
            .contentType(MediaType.APPLICATION_JSON)
            .content(passengerBody(otherPassenger.email())))
        .andExpect(status().isForbidden());
    mvc.perform(delete("/api/passengers/{id}", otherPassenger.id()).headers(credentials(passenger)))
        .andExpect(status().isForbidden());
  }

  @Test
  void passengerReservationHistoryUsesAuthenticatedIdentityInsteadOfRequestParameters() throws Exception {
    mvc.perform(get("/api/passengers/{id}/reservations", passenger.id())
            .param("requestingPassengerId", passenger.id().toString())
            .headers(credentials(passenger)))
        .andExpect(status().isOk());
    mvc.perform(get("/api/passengers/{id}/reservations", otherPassenger.id())
            .param("requestingPassengerId", otherPassenger.id().toString())
            .headers(credentials(passenger)))
        .andExpect(status().isForbidden());
    mvc.perform(get("/api/passengers/{id}/reservations", passenger.id()).headers(credentials(driver)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(0));
  }

  @Test
  void onlyDriversCanPublishAndManageTripsTheyOwn() throws Exception {
    long vehicleId = createVehicle(driver);
    String tripBody = tripBody(vehicleId);
    mvc.perform(post("/api/trips").headers(credentials(passenger))
            .contentType(MediaType.APPLICATION_JSON).content(tripBody))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.path").value("/api/trips"));
    mvc.perform(post("/api/trips").headers(credentials(otherDriver))
            .contentType(MediaType.APPLICATION_JSON).content(withOwner(tripBody, "driverId", driver)))
        .andExpect(status().isForbidden());
    mvc.perform(post("/api/trips").headers(credentials(otherDriver))
            .contentType(MediaType.APPLICATION_JSON).content(tripBody))
        .andExpect(status().isForbidden());

    long tripId = publishTrip(driver, vehicleId);
    for (Profile actor : new Profile[] { driver, passenger }) {
      mvc.perform(get("/api/trips/{id}", tripId).headers(credentials(actor)))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.driverId").value(driver.id()));
      mvc.perform(get("/api/trips/search").headers(credentials(actor))
              .param("departureCity", "Rabat").param("arrivalCity", "Casablanca"))
          .andExpect(status().isOk());
    }
    mvc.perform(patch("/api/trips/{id}/complete", tripId).headers(credentials(otherDriver))
            .param("driverId", driver.id().toString()))
        .andExpect(status().isForbidden());
    mvc.perform(patch("/api/trips/{id}/cancel", tripId).headers(credentials(passenger)))
        .andExpect(status().isForbidden());
    mvc.perform(delete("/api/trips/{id}", tripId).headers(credentials(driver)))
        .andExpect(status().isForbidden());
    mvc.perform(put("/api/trips/{id}", tripId).headers(credentials(driver)))
        .andExpect(status().isForbidden());
    mvc.perform(patch("/api/trips/{id}/cancel", tripId).headers(credentials(driver)))
        .andExpect(status().isNoContent());
  }

  @Test
  void publicTripListIncludesOrderedStopsAndAvailabilityForPersistedTrips() throws Exception {
    long tripId = publishTrip(driver, createVehicle(driver));
    long fullTripId = publishTrip(otherDriver, createVehicle(otherDriver));
    long cancelledReservationId = bookTrip(passenger, tripId);
    mvc.perform(patch("/api/reservations/{id}/cancel", cancelledReservationId).headers(credentials(passenger)))
        .andExpect(status().isNoContent());
    bookTrip(otherPassenger, tripId);
    bookTrip(passenger, fullTripId);
    bookTrip(otherPassenger, fullTripId);

    String trip = "$[?(@.id == " + tripId + ")]";
    String fullTrip = "$[?(@.id == " + fullTripId + ")]";
    mvc.perform(get("/api/trajets"))
        .andExpect(status().isOk())
        .andExpect(jsonPath(trip + ".departureCity").value("Rabat"))
        .andExpect(jsonPath(trip + ".arrivalCity").value("Casablanca"))
        .andExpect(jsonPath(trip + ".departureDate").isNotEmpty())
        .andExpect(jsonPath(trip + ".driverName").value("Test Driver"))
        .andExpect(jsonPath(trip + ".vehicleBrand").value("Test"))
        .andExpect(jsonPath(trip + ".vehicleModel").value("Car"))
        .andExpect(jsonPath(trip + ".price").value(50.0))
        .andExpect(jsonPath(trip + ".remainingSeats").value(1))
        .andExpect(jsonPath(trip + ".status").value("PUBLISHED"))
        .andExpect(jsonPath(trip + ".stopPoints[0].city").value("Rabat"))
        .andExpect(jsonPath(trip + ".stopPoints[0].priceFromDeparture").value(0.0))
        .andExpect(jsonPath(trip + ".stopPoints[1].city").value("Casablanca"))
        .andExpect(jsonPath(trip + ".stopPoints[1].priceFromDeparture").value(50.0))
        .andExpect(jsonPath(trip + ".stopPoints[1].passingTime").isNotEmpty())
        .andExpect(jsonPath(fullTrip + ".remainingSeats").value(0))
        .andExpect(jsonPath(fullTrip + ".status").value("FULL"))
        .andExpect(jsonPath("$[*].email").isEmpty())
        .andExpect(jsonPath("$[*].licensePlate").isEmpty());
  }

  @Test
  void reservationWritesAndReadsAreScopedToTheAuthenticatedProfile() throws Exception {
    long tripId = publishTrip(driver, createVehicle(driver));
    long otherTripId = publishTrip(otherDriver, createVehicle(otherDriver));
    mvc.perform(post("/api/reservations").headers(credentials(driver))
            .contentType(MediaType.APPLICATION_JSON).content(reservationBody(tripId)))
        .andExpect(status().isForbidden());
    mvc.perform(post("/api/reservations").headers(credentials(otherPassenger))
            .contentType(MediaType.APPLICATION_JSON)
            .content(withOwner(reservationBody(tripId), "passengerId", passenger)))
        .andExpect(status().isForbidden());

    long reservationId = bookTrip(passenger, tripId);
    long otherReservationId = bookTrip(otherPassenger, tripId);
    long otherTripReservationId = bookTrip(passenger, otherTripId);
    mvc.perform(get("/api/reservations/{id}", reservationId))
        .andExpect(status().isUnauthorized());
    mvc.perform(get("/api/reservations/{id}", reservationId).headers(credentials(otherPassenger)))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    mvc.perform(get("/api/reservations/{id}", reservationId).headers(credentials(otherDriver)))
        .andExpect(status().isForbidden());
    for (Profile actor : new Profile[] { passenger, driver }) {
      mvc.perform(get("/api/reservations/{id}", reservationId).headers(credentials(actor)))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.passengerId").value(passenger.id()));
    }
    mvc.perform(get("/api/reservations").headers(credentials(passenger)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[*].id").value(containsInAnyOrder((int) reservationId, (int) otherTripReservationId)));
    mvc.perform(get("/api/reservations").headers(credentials(driver)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[*].id").value(containsInAnyOrder((int) reservationId, (int) otherReservationId)));
    mvc.perform(get("/api/passengers/{id}/reservations", passenger.id()).headers(credentials(driver)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(1))
        .andExpect(jsonPath("$.content[0].id").value(reservationId));

    mvc.perform(patch("/api/reservations/{id}/cancel", reservationId).headers(credentials(otherPassenger))
            .param("passengerId", passenger.id().toString()))
        .andExpect(status().isForbidden());
    mvc.perform(patch("/api/reservations/{id}/cancel", reservationId).headers(credentials(driver)))
        .andExpect(status().isForbidden());
    mvc.perform(put("/api/reservations/{id}", reservationId).headers(credentials(passenger)))
        .andExpect(status().isForbidden());
    mvc.perform(delete("/api/reservations/{id}", reservationId).headers(credentials(passenger)))
        .andExpect(status().isForbidden());
    mvc.perform(patch("/api/reservations/{id}/cancel", reservationId).headers(credentials(passenger)))
        .andExpect(status().isNoContent());
  }

  @Test
  void onlyTheOwningDriverCanManageVehiclesAndVehicleMustMatchRouteOwner() throws Exception {
    long driverVehicleId = createVehicle(driver);
    long otherDriverVehicleId = createVehicle(otherDriver);

    mvc.perform(get("/api/drivers/{driverId}/vehicles", driver.id()).headers(credentials(driver)))
        .andExpect(status().isOk());
    mvc.perform(get("/api/drivers/{driverId}/vehicles/{id}", driver.id(), driverVehicleId)
            .headers(credentials(driver)))
        .andExpect(status().isOk());
    mvc.perform(put("/api/drivers/{driverId}/vehicles/{id}", driver.id(), driverVehicleId)
            .headers(credentials(driver))
            .contentType(MediaType.APPLICATION_JSON)
            .content(vehicleBody(driver.id(), "CAR-" + driver.id())))
        .andExpect(status().isOk());

    mvc.perform(get("/api/drivers/{driverId}/vehicles", driver.id()).headers(credentials(passenger)))
        .andExpect(status().isForbidden());
    mvc.perform(post("/api/drivers/{driverId}/vehicles", driver.id())
            .headers(credentials(passenger))
            .contentType(MediaType.APPLICATION_JSON)
            .content(vehicleBody(driver.id(), "PASSENGER-CAR")))
        .andExpect(status().isForbidden());
    mvc.perform(get("/api/drivers/{driverId}/vehicles", otherDriver.id()).headers(credentials(driver)))
        .andExpect(status().isForbidden());
    mvc.perform(get("/api/drivers/{driverId}/vehicles/{id}", driver.id(), otherDriverVehicleId)
            .headers(credentials(driver)))
        .andExpect(status().isForbidden());
    mvc.perform(put("/api/drivers/{driverId}/vehicles/{id}", driver.id(), otherDriverVehicleId)
            .headers(credentials(driver))
            .contentType(MediaType.APPLICATION_JSON)
            .content(vehicleBody(driver.id(), "ROUTE-MISMATCH-" + driver.id())))
        .andExpect(status().isForbidden());
    mvc.perform(put("/api/drivers/{driverId}/vehicles/{id}", otherDriver.id(), otherDriverVehicleId)
            .headers(credentials(driver))
            .contentType(MediaType.APPLICATION_JSON)
            .content(vehicleBody(otherDriver.id(), "OTHER-CAR")))
        .andExpect(status().isForbidden());
    mvc.perform(delete("/api/drivers/{driverId}/vehicles/{id}", otherDriver.id(), otherDriverVehicleId)
            .headers(credentials(driver)))
        .andExpect(status().isForbidden());
    mvc.perform(delete("/api/drivers/{driverId}/vehicles/{id}", driver.id(), driverVehicleId)
            .headers(credentials(driver)))
        .andExpect(status().isNoContent());
  }

  private Profile registerDriver(String email) throws Exception {
    String body = """
        {"firstName":"Test","lastName":"Driver","email":"%s","phone":"0600000000",
         "licenseNumber":"LIC-%s","password":"%s"}
        """.formatted(email, UUID.randomUUID(), PASSWORD);
    return register("/api/auth/register/driver", body, email);
  }

  private Profile registerPassenger(String email) throws Exception {
    String body = """
        {"firstName":"Test","lastName":"Passenger","email":"%s","phone":"0600000000",
         "password":"%s"}
        """.formatted(email, PASSWORD);
    return register("/api/auth/register/passenger", body, email);
  }

  private Profile register(String path, String body, String email) throws Exception {
    MvcResult result = mvc.perform(post(path)
            .contentType(MediaType.APPLICATION_JSON)
            .content(body))
        .andExpect(status().isCreated())
        .andReturn();
    String loginBody = """
        {"email":"%s","password":"%s"}
        """.formatted(email, PASSWORD);
    String loginResponse = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
            .content(loginBody))
        .andExpect(status().isOk())
        .andReturn().getResponse().getContentAsString();
    return new Profile(extractId(result), email, JsonPath.read(loginResponse, "$.accessToken"));
  }

  private long publishTrip(Profile owner, long vehicleId) throws Exception {
    return extractId(mvc.perform(post("/api/trips").headers(credentials(owner))
            .contentType(MediaType.APPLICATION_JSON).content(tripBody(vehicleId)))
        .andExpect(status().isCreated())
        .andReturn());
  }

  private long bookTrip(Profile owner, long tripId) throws Exception {
    return extractId(mvc.perform(post("/api/reservations").headers(credentials(owner))
            .contentType(MediaType.APPLICATION_JSON).content(reservationBody(tripId)))
        .andExpect(status().isCreated())
        .andReturn());
  }

  private String tripBody(long vehicleId) {
    LocalDateTime departure = LocalDateTime.now().plusDays(3).withNano(0);
    return """
        {"vehicleId":%d,"offeredSeats":2,"stopPoints":[
          {"city":"Rabat","passingTime":"%s","priceFromDeparture":0},
          {"city":"Casablanca","passingTime":"%s","priceFromDeparture":50}]}
        """.formatted(vehicleId, departure, departure.plusHours(1));
  }

  private String reservationBody(long tripId) {
    return """
        {"tripId":%d,"boardingPoint":"Rabat","dropOffPoint":"Casablanca","numberOfSeats":1,
         "totalAmount":50,"reservationDate":"%s","status":"CONFIRMED"}
        """.formatted(tripId, LocalDateTime.now().withNano(0));
  }

  private String withOwner(String body, String field, Profile owner) {
    return "{\"%s\":%d,%s".formatted(field, owner.id(), body.substring(1));
  }

  private long createVehicle(Profile owner) throws Exception {
    MvcResult result = mvc.perform(post("/api/drivers/{driverId}/vehicles", owner.id())
            .headers(credentials(owner))
            .contentType(MediaType.APPLICATION_JSON)
            .content(vehicleBody(owner.id(), "CAR-" + owner.id())))
        .andExpect(status().isCreated())
        .andReturn();
    return extractId(result);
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

  private HttpHeaders credentials(Profile profile) {
    HttpHeaders headers = new HttpHeaders();
    headers.setBearerAuth(profile.accessToken());
    return headers;
  }

  private record Profile(Long id, String email, String accessToken) {
  }
}
