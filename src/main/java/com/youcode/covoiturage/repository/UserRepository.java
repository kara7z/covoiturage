package com.youcode.covoiturage.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.youcode.covoiturage.entity.User;

public interface UserRepository extends JpaRepository<User, Long> {

  Optional<User> findByEmail(String email);

  Optional<User> findByDriver_Id(Long driverId);

  Optional<User> findByPassenger_Id(Long passengerId);
}
