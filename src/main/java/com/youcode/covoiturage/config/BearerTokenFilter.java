package com.youcode.covoiturage.config;

import java.io.IOException;
import java.util.List;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import com.youcode.covoiturage.service.AccessTokenService;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class BearerTokenFilter extends OncePerRequestFilter {

  private final AccessTokenService accessTokenService;

  @Override
  protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
      FilterChain filterChain) throws ServletException, IOException {
    String authorization = request.getHeader("Authorization");
    if (authorization != null && authorization.startsWith("Bearer ")) {
      try {
        AccessTokenService.AccessIdentity identity =
            accessTokenService.read(authorization.substring(7));
        var authentication = new UsernamePasswordAuthenticationToken(identity.email(), null,
            List.of(new SimpleGrantedAuthority("ROLE_" + identity.role().name())));
        SecurityContextHolder.getContext().setAuthentication(authentication);
      } catch (IllegalArgumentException exception) {
        SecurityContextHolder.clearContext();
      }
    }
    filterChain.doFilter(request, response);
  }
}
