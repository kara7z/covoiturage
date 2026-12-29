package com.youcode.covoiturage.paiement.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.config.EnableSpringDataWebSupport;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.youcode.covoiturage.audit.StructuredAuditLogger;
import com.youcode.covoiturage.config.SecurityConfig;
import com.youcode.covoiturage.config.SecurityErrorResponseWriter;
import com.youcode.covoiturage.entity.UserAccount;
import com.youcode.covoiturage.enums.UserRole;
import com.youcode.covoiturage.exception.BusinessRuleException;
import com.youcode.covoiturage.exception.ForbiddenException;
import com.youcode.covoiturage.exception.ResourceNotFoundException;
import com.youcode.covoiturage.paiement.dto.PaymentRequest;
import com.youcode.covoiturage.paiement.dto.PaymentResponse;
import com.youcode.covoiturage.paiement.entity.PaymentMode;
import com.youcode.covoiturage.paiement.entity.PaymentStatus;
import com.youcode.covoiturage.paiement.service.PaymentService;
import com.youcode.covoiturage.repository.UserAccountRepository;
import com.youcode.covoiturage.security.ProfileAuthorizationService;
import com.youcode.covoiturage.service.AccessTokenService;

@WebMvcTest(PaymentController.class)
@Import({SecurityConfig.class, SecurityErrorResponseWriter.class})
@EnableWebSecurity
@EnableSpringDataWebSupport
class PaymentControllerTest {

  private static final String PATH = "/api/paiements";
  private static final String BODY = "{\"reservationId\":10,\"mode\":\"CARTE\"}";
  private static final PaymentRequest REQUEST = new PaymentRequest(10L, PaymentMode.CARTE);

  @Autowired
  private MockMvc mvc;

  @MockitoBean
  private PaymentService payments;
  @MockitoBean
  private ProfileAuthorizationService profiles;
  @MockitoBean
  private StructuredAuditLogger auditLogger;
  @MockitoBean
  private AccessTokenService tokens;
  @MockitoBean
  private UserAccountRepository accounts;

  @Test
  void createsPaymentWithExpectedJson() throws Exception {
    authenticate(UserRole.PASSENGER);
    when(payments.pay(1L, REQUEST)).thenReturn(response(PaymentStatus.PAYE));

    mvc.perform(payment(BODY).header(HttpHeaders.AUTHORIZATION, "Bearer test-token"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.reservationId").value(10))
        .andExpect(jsonPath("$.amount").value(50.0))
        .andExpect(jsonPath("$.mode").value("CARTE"))
        .andExpect(jsonPath("$.status").value("PAYE"));
  }

  @Test
  void validatesReservationIdAndMode() throws Exception {
    authenticate(UserRole.PASSENGER);
    mvc.perform(payment("{\"mode\":\"CARTE\"}").header(HttpHeaders.AUTHORIZATION, "Bearer test-token"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.title").value("VALIDATION_ERROR"))
        .andExpect(jsonPath("$.errors.reservationId").exists());
    mvc.perform(payment("{\"reservationId\":10,\"mode\":\"CHECK\"}")
            .header(HttpHeaders.AUTHORIZATION, "Bearer test-token"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.title").value("INVALID_BODY"));
  }

  @Test
  void rejectsMissingJwtAndDriverRole() throws Exception {
    mvc.perform(payment(BODY)).andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    authenticate(UserRole.DRIVER);
    mvc.perform(payment(BODY).header(HttpHeaders.AUTHORIZATION, "Bearer test-token"))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("FORBIDDEN"));
  }

  @Test
  void preservesErrorShapeForNotOwnerNotFoundAndConflict() throws Exception {
    authenticate(UserRole.PASSENGER);
    when(payments.pay(1L, REQUEST)).thenThrow(new ForbiddenException("Not the owner"))
        .thenThrow(new ResourceNotFoundException("Reservation not found"))
        .thenThrow(new BusinessRuleException("RESERVATION_ALREADY_PAID", "Already paid"));

    mvc.perform(payment(BODY).header(HttpHeaders.AUTHORIZATION, "Bearer test-token"))
        .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("FORBIDDEN"));
    mvc.perform(payment(BODY).header(HttpHeaders.AUTHORIZATION, "Bearer test-token"))
        .andExpect(status().isNotFound()).andExpect(jsonPath("$.title").value("RESOURCE_NOT_FOUND"));
    mvc.perform(payment(BODY).header(HttpHeaders.AUTHORIZATION, "Bearer test-token"))
        .andExpect(status().isConflict()).andExpect(jsonPath("$.title").value("RESERVATION_ALREADY_PAID"));
  }

  @Test
  void readsAndPagesPaymentsForTheAuthenticatedPassenger() throws Exception {
    authenticate(UserRole.PASSENGER);
    when(payments.find(1L, 20L)).thenReturn(response(PaymentStatus.PAYE));
    when(payments.findMine(eq(1L), any(Pageable.class))).thenAnswer(invocation ->
        new PageImpl<>(List.of(response(PaymentStatus.PAYE)), invocation.getArgument(1), 1));

    mvc.perform(get(PATH + "/20").header(HttpHeaders.AUTHORIZATION, "Bearer test-token"))
        .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(20));
    mvc.perform(get(PATH + "/mes-paiements").param("size", "1")
            .header(HttpHeaders.AUTHORIZATION, "Bearer test-token"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content[0].id").value(20))
        .andExpect(jsonPath("$.page.size").value(1))
        .andExpect(jsonPath("$.page.totalElements").value(1));
  }

  @Test
  void returnsRefundedPayment() throws Exception {
    authenticate(UserRole.PASSENGER);
    when(payments.refund(1L, 20L)).thenReturn(response(PaymentStatus.REMBOURSE));

    mvc.perform(post(PATH + "/20/remboursement").header(HttpHeaders.AUTHORIZATION, "Bearer test-token"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("REMBOURSE"));
  }

  private void authenticate(UserRole role) {
    String email = "profile@example.com";
    UserAccount account = mock(UserAccount.class);
    when(account.isEnabled()).thenReturn(true);
    when(account.getEmail()).thenReturn(email);
    when(account.getRole()).thenReturn(role);
    when(tokens.read("test-token")).thenReturn(new AccessTokenService.AccessIdentity(email, role));
    when(accounts.findByEmail(email)).thenReturn(Optional.of(account));
    when(profiles.requireProfileId(any(), eq(UserRole.PASSENGER))).thenReturn(1L);
  }

  private MockHttpServletRequestBuilder payment(String body) {
    return post(PATH).contentType(MediaType.APPLICATION_JSON).content(body);
  }

  private PaymentResponse response(PaymentStatus status) {
    return new PaymentResponse(20L, 10L, new BigDecimal("50.00"), PaymentMode.CARTE, status);
  }
}
