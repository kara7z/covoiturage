package com.youcode.covoiturage.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.youcode.covoiturage.entity.UserAccount;

public interface UserAccountRepository extends JpaRepository<UserAccount, Long> {

  Optional<UserAccount> findByEmail(String email);

  boolean existsByEmail(String email);

  Optional<UserAccount> findByDriver_Id(Long driverId);

  Optional<UserAccount> findByPassenger_Id(Long passengerId);
}
