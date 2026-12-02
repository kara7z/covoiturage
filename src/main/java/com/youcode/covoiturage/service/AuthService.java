package com.youcode.covoiturage.service;

import com.youcode.covoiturage.dto.LoginRequestDTO;

/**
 * AuthService
 */
public interface AuthService {
  public void login(LoginRequestDTO requestDTO);
}
