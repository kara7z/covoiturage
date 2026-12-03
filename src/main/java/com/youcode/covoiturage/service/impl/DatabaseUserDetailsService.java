package com.youcode.covoiturage.service.impl;

import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import com.youcode.covoiturage.repository.UserRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class DatabaseUserDetailsService implements UserDetailsService {

  private final UserRepository userRepository;

  @Override
  public UserDetails loadUserByUsername(String email) {
    var account = userRepository.findByEmail(email)
        .orElseThrow(() -> new UsernameNotFoundException("User account not found"));

    return User.withUsername(account.getEmail())
        .password(account.getPasswordHash())
        .roles(account.getRole().name())
        .build();
  }
}
