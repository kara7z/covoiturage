package com.youcode.covoiturage.entity;

import org.hibernate.annotations.Check;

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
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Authentication account linked to exactly one {@link Driver} or
 * {@link Passenger} profile.
 */
@Entity
@Table(name = "user_accounts")
@Check(name = "ck_user_account_role_profile", constraints = """
    (role = 'CONDUCTEUR' and driver_id is not null and passenger_id is null)
    or (role = 'PASSAGER' and passenger_id is not null and driver_id is null)
    """)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class User {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Email
  @NotBlank
  @Column(nullable = false, unique = true)
  private String email;

  @JsonIgnore
  @NotBlank
  @Pattern(regexp = "\\$2[aby]\\$(0[4-9]|[12][0-9]|3[01])\\$[./A-Za-z0-9]{53}",
      message = "Password must be a BCrypt hash")
  @Column(name = "password_hash", nullable = false)
  private String passwordHash;

  @NotNull
  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  private UserRole role;

  @OneToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "driver_id", unique = true)
  private Driver driver;

  @OneToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "passenger_id", unique = true)
  private Passenger passenger;

  public User(Driver driver, String passwordHash) {
    this.email = driver.getEmail();
    this.passwordHash = passwordHash;
    this.role = UserRole.CONDUCTEUR;
    this.driver = driver;
  }

  public User(Passenger passenger, String passwordHash) {
    this.email = passenger.getEmail();
    this.passwordHash = passwordHash;
    this.role = UserRole.PASSAGER;
    this.passenger = passenger;
  }
}
