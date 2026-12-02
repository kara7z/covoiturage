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
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "user_accounts")
@Check(name = "ck_user_account_role_profile", constraints = """
    (role = 'DRIVER' and driver_id is not null and passenger_id is null)
    or (role = 'PASSENGER' and passenger_id is not null and driver_id is null)
    """)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserAccount {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false, unique = true)
  private String email;

  @JsonIgnore
  @Column(name = "password_hash", nullable = false)
  private String passwordHash;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  private UserRole role;

  @OneToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "driver_id", unique = true)
  private Driver driver;

  @OneToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "passenger_id", unique = true)
  private Passenger passenger;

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
}
