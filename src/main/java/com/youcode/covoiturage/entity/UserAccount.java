package com.youcode.covoiturage.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.youcode.covoiturage.enums.UserRole;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.OneToMany;
import java.util.ArrayList;
import java.util.List;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * UserAccount
 */
@Entity
@Table(name = "user_accounts")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserAccount {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Email
  @NotBlank
  @Column(nullable = false, unique = true)
  private String email;

  @JsonIgnore
  @NotBlank
  @Column(name = "password_hash", nullable = false)
  private String passwordHash;

  @NotNull
  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  private UserRole role;

  @Column(nullable = false, columnDefinition = "boolean default true")
  private boolean enabled = true;

  @OneToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "driver_id", unique = true)
  private Driver driver;

  @OneToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "passenger_id", unique = true)
  private Passenger passenger;

  @OneToMany(mappedBy = "userAccount")
  private List<RefreshToken> refreshTokens = new ArrayList<>();

  public UserAccount(Driver driver, String passwordHash) {
    this.email = driver.getEmail();
    this.passwordHash = passwordHash;
    this.role = UserRole.DRIVER;
    this.driver = driver;
  }

  public UserAccount(Passenger passenger, String passwordHash) {
    this.email = passenger.getEmail();
    this.passwordHash = passwordHash;
    this.role = UserRole.PASSENGER;
    this.passenger = passenger;
  }

  public void disable() {
    this.enabled = false;
  }
}
