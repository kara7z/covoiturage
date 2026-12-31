package com.youcode.covoiturage.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.youcode.covoiturage.dto.PublicTripResponseDTO;
import com.youcode.covoiturage.service.TripService;

import lombok.RequiredArgsConstructor;

@RestController
@RequiredArgsConstructor
public class PublicTripController {

  private final TripService tripService;

  @GetMapping("/api/trajets")
  public List<PublicTripResponseDTO> listTrips() {
    return tripService.findAllPublic();
  }
}
