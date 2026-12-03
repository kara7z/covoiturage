package com.youcode.covoiturage.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import com.youcode.covoiturage.entity.Driver;
import com.youcode.covoiturage.entity.Passenger;
import com.youcode.covoiturage.entity.UserAccount;
import com.youcode.covoiturage.enums.UserRole;

import jakarta.persistence.EntityManager;

@DataJpaTest
class UserAccountRepositoryTest {

  @Autowired
  private UserAccountRepository userAccountRepository;

  @Autowired
  private DriverRepository driverRepository;

  @Autowired
  private PassengerRepository passengerRepository;

  @Autowired
  private EntityManager entityManager;

  private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

  @Test
  void linksAccountToDriverProfileAndStoresHashedPassword() {
    Driver driver = driverRepository.save(driver("driver@example.com", "LIC-1"));
    String passwordHash = passwordEncoder.encode("secret");

    UserAccount account = userAccountRepository.saveAndFlush(new UserAccount(driver, passwordHash));
    entityManager.clear();

    UserAccount reloaded = userAccountRepository.findByDriver_Id(driver.getId()).orElseThrow();
    assertThat(reloaded.getId()).isEqualTo(account.getId());
    assertThat(reloaded.getEmail()).isEqualTo("driver@example.com");
    assertThat(reloaded.getRole()).isEqualTo(UserRole.CONDUCTEUR);
    assertThat(reloaded.getDriver().getId()).isEqualTo(driver.getId());
    assertThat(reloaded.getPassenger()).isNull();
    assertThat(reloaded.getPasswordHash()).isEqualTo(passwordHash).isNotEqualTo("secret");
    assertThat(passwordEncoder.matches("secret", reloaded.getPasswordHash())).isTrue();
  }

  @Test
  void linksAccountToPassengerProfile() {
    Passenger passenger = passengerRepository.save(passenger("passenger@example.com"));
    String passwordHash = passwordEncoder.encode("secret");

    UserAccount account = userAccountRepository.saveAndFlush(new UserAccount(passenger, passwordHash));
    entityManager.clear();

    UserAccount reloaded = userAccountRepository.findByPassenger_Id(passenger.getId()).orElseThrow();
    assertThat(reloaded.getId()).isEqualTo(account.getId());
    assertThat(reloaded.getEmail()).isEqualTo("passenger@example.com");
    assertThat(reloaded.getRole()).isEqualTo(UserRole.PASSAGER);
    assertThat(reloaded.getPassenger().getId()).isEqualTo(passenger.getId());
    assertThat(reloaded.getDriver()).isNull();
  }

  @Test
  void rejectsTwoAccountsWithTheSameEmail() {
    Driver driver = driverRepository.save(driver("shared@example.com", "LIC-1"));
    Passenger passenger = passengerRepository.save(passenger("shared@example.com"));

    userAccountRepository.saveAndFlush(new UserAccount(driver, passwordEncoder.encode("secret")));

    assertThatThrownBy(() -> userAccountRepository.saveAndFlush(
        new UserAccount(passenger, passwordEncoder.encode("secret"))))
        .isInstanceOf(DataIntegrityViolationException.class);
  }

  private Driver driver(String email, String licenseNumber) {
    return Driver.builder()
        .firstName("A")
        .lastName("Driver")
        .email(email)
        .phone("0600000000")
        .licenseNumber(licenseNumber)
        .build();
  }

  private Passenger passenger(String email) {
    return Passenger.builder()
        .firstName("A")
        .lastName("Passenger")
        .email(email)
        .phone("0610000000")
        .build();
  }
}
