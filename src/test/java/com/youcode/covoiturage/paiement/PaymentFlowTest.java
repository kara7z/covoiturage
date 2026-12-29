package com.youcode.covoiturage.paiement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.jayway.jsonpath.JsonPath;

@SpringBootTest(properties = {
    "app.seed.enabled=false",
    "spring.datasource.url=jdbc:h2:mem:payment-flow;MODE=PostgreSQL;DB_CLOSE_DELAY=-1"
})
@AutoConfigureMockMvc
class PaymentFlowTest {

  private static final String PAYMENTS = "/api/payments";
  private static final String RESERVATIONS = "/api/reservations";
  private static final String PASSWORD = "payment-flow-test-password";

  @Autowired
  private MockMvc mvc;

  @Test
  void booksPaysCancelsAndRefundsThroughTheApi() throws Exception {
    Actor hamid = register("Hamid", true);
    Actor salma = register("Salma", false);
    Actor imane = register("Imane", false);
    Actor karim = register("Karim", false);
    long trip = publishTrip(hamid);
    long salmaReservation = reserve(salma, trip, "Settat", "Marrakech");
    long karimReservation = reserve(karim, trip, "Marrakech", "Agadir");

    mvc.perform(payment(imane, salmaReservation, "CARTE")).andExpect(status().isForbidden());
    mvc.perform(payment(hamid, salmaReservation, "CARTE")).andExpect(status().isForbidden());
    mvc.perform(payment(salma, 9999L, "CARTE")).andExpect(status().isNotFound());

    try (ExecutorService threads = Executors.newFixedThreadPool(2)) {
      CountDownLatch ready = new CountDownLatch(2);
      Future<Integer> first = threads.submit(() -> concurrentPayment(ready, salma, salmaReservation));
      Future<Integer> second = threads.submit(() -> concurrentPayment(ready, salma, salmaReservation));
      assertThat(new int[] {first.get(10, TimeUnit.SECONDS), second.get(10, TimeUnit.SECONDS)})
          .containsExactlyInAnyOrder(201, 409);
    }
    long salmaPayment = number(mvc.perform(get(PAYMENTS + "/my-payments").headers(salma.headers()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.page.totalElements").value(1))
        .andExpect(jsonPath("$.content[0].amount").value(50.0))
        .andExpect(jsonPath("$.content[0].status").value("PAYE")), "$.content[0].id");
    mvc.perform(get(PAYMENTS + "/{id}", salmaPayment).headers(imane.headers())).andExpect(status().isForbidden());
    mvc.perform(get(PAYMENTS + "/my-payments").headers(imane.headers()))
        .andExpect(status().isOk()).andExpect(jsonPath("$.page.totalElements").value(0));

    long karimPayment = number(mvc.perform(payment(karim, karimReservation, "ESPECES"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.amount").value(160.0))
        .andExpect(jsonPath("$.status").value("PAYE")), "$.id");
    mvc.perform(post(PAYMENTS + "/{id}/refund", karimPayment).headers(karim.headers()))
        .andExpect(status().isConflict());
    mvc.perform(patch(RESERVATIONS + "/{id}/cancel", karimReservation).headers(karim.headers()))
        .andExpect(status().isNoContent());
    mvc.perform(payment(karim, karimReservation, "ESPECES"))
        .andExpect(status().isConflict()).andExpect(jsonPath("$.title").value("RESERVATION_NOT_CONFIRMED"));
    mvc.perform(post(PAYMENTS + "/{id}/refund", karimPayment).headers(karim.headers()))
        .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("REMBOURSE"));
    mvc.perform(post(PAYMENTS + "/{id}/refund", karimPayment).headers(karim.headers()))
        .andExpect(status().isConflict());
    mvc.perform(get(PAYMENTS + "/{id}", karimPayment).headers(karim.headers()))
        .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("REMBOURSE"));
  }

  private int concurrentPayment(CountDownLatch ready, Actor passenger, long reservation) throws Exception {
    ready.countDown();
    assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
    return mvc.perform(payment(passenger, reservation, "CARTE")).andReturn().getResponse().getStatus();
  }

  private MockHttpServletRequestBuilder payment(Actor passenger, long reservation, String mode) {
    return post(PAYMENTS).headers(passenger.headers()).contentType(MediaType.APPLICATION_JSON)
        .content("{\"reservationId\":%d,\"mode\":\"%s\"}".formatted(reservation, mode));
  }

  private Actor register(String name, boolean driver) throws Exception {
    String email = name.toLowerCase(Locale.ROOT) + "@payment.test";
    String role = driver ? "driver" : "passenger";
    String extra = driver ? ",\"licenseNumber\":\"PAYMENT-DEMO\"}" : "}";
    String registration = """
        {"firstName":"%s","lastName":"Test","email":"%s","phone":"0600000000","password":"%s"
        """.formatted(name, email, PASSWORD).stripTrailing() + extra;
    long id = number(mvc.perform(post("/api/auth/register/" + role).contentType(MediaType.APPLICATION_JSON)
        .content(registration)).andExpect(status().isCreated()), "$.id");
    String login = "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, PASSWORD);
    String json = body(mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(login))
        .andExpect(status().isOk()));
    HttpHeaders headers = new HttpHeaders();
    headers.setBearerAuth(JsonPath.read(json, "$.accessToken"));
    return new Actor(id, headers);
  }

  private long publishTrip(Actor driver) throws Exception {
    long vehicle = number(mvc.perform(post("/api/drivers/{id}/vehicles", driver.id()).headers(driver.headers())
        .contentType(MediaType.APPLICATION_JSON).content("""
            {"driverId":%d,"brand":"Test","model":"Car","licensePlate":"PAYMENT-160","color":"Blue",
             "passengerCapacity":4}
            """.formatted(driver.id()))).andExpect(status().isCreated()), "$.id");
    LocalDateTime departure = LocalDateTime.now().plusDays(3).withNano(0);
    String trip = """
        {"vehicleId":%d,"offeredSeats":4,"stopPoints":[
          {"city":"Casablanca","passingTime":"%s","priceFromDeparture":0},
          {"city":"Settat","passingTime":"%s","priceFromDeparture":70},
          {"city":"Marrakech","passingTime":"%s","priceFromDeparture":120},
          {"city":"Agadir","passingTime":"%s","priceFromDeparture":280}]}
        """.formatted(vehicle, departure, departure.plusHours(1), departure.plusHours(3), departure.plusHours(6));
    return number(mvc.perform(post("/api/trips").headers(driver.headers()).contentType(MediaType.APPLICATION_JSON)
        .content(trip)).andExpect(status().isCreated()), "$.id");
  }

  private long reserve(Actor passenger, long trip, String from, String to) throws Exception {
    String reservation = """
        {"tripId":%d,"boardingPoint":"%s","dropOffPoint":"%s","numberOfSeats":1,
         "totalAmount":1,"reservationDate":"%s","status":"CONFIRMED"}
        """.formatted(trip, from, to, LocalDateTime.now().withNano(0));
    return number(mvc.perform(post(RESERVATIONS).headers(passenger.headers()).contentType(MediaType.APPLICATION_JSON)
        .content(reservation)).andExpect(status().isCreated()), "$.id");
  }

  private static long number(ResultActions result, String path) throws Exception {
    return JsonPath.<Number>read(body(result), path).longValue();
  }

  private static String body(ResultActions result) throws Exception {
    return result.andReturn().getResponse().getContentAsString();
  }

  private record Actor(long id, HttpHeaders headers) {
  }
}
