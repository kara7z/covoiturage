package com.youcode.covoiturage.service.impl;

import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import com.youcode.covoiturage.entity.UserAccount;
import com.youcode.covoiturage.repository.UserAccountRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class DatabaseUserDetailsService implements UserDetailsService {

  private final UserAccountRepository userAccountRepository;

  @Override
  public UserDetails loadUserByUsername(String email) {
    UserAccount account = userAccountRepository.findByEmail(email)
        .orElseThrow(() -> new UsernameNotFoundException("User account not found"));

    return User.withUsername(account.getEmail())
        .password(account.getPasswordHash())
        .roles(account.getRole().name())
        .disabled(!account.isEnabled())
        .build();
  }
}
