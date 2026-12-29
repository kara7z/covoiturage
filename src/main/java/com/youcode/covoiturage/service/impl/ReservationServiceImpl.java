package com.youcode.covoiturage.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.youcode.covoiturage.dto.ReservationRequestDTO;
import com.youcode.covoiturage.dto.ReservationResponseDTO;
import com.youcode.covoiturage.entity.Passenger;
import com.youcode.covoiturage.entity.Reservation;
import com.youcode.covoiturage.entity.StopPoint;
import com.youcode.covoiturage.entity.Trip;
import com.youcode.covoiturage.enums.ReservationStatus;
import com.youcode.covoiturage.enums.TripStatus;
import com.youcode.covoiturage.enums.UserRole;
import com.youcode.covoiturage.exception.BadRequestException;
import com.youcode.covoiturage.exception.BusinessRuleException;
import com.youcode.covoiturage.exception.ForbiddenException;
import com.youcode.covoiturage.exception.ResourceNotFoundException;
import com.youcode.covoiturage.mapper.ReservationMapper;
import com.youcode.covoiturage.repository.PassengerRepository;
import com.youcode.covoiturage.repository.ReservationRepository;
import com.youcode.covoiturage.repository.TripRepository;
import com.youcode.covoiturage.security.ProfileAuthorizationService;
import com.youcode.covoiturage.security.ProfileAuthorizationService.AuthenticatedProfile;
import com.youcode.covoiturage.service.ReservationService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * ReservationServiceImpl
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReservationServiceImpl implements ReservationService {

  private final ReservationRepository reservationRepository;
  private final PassengerRepository passengerRepository;
  private final TripRepository tripRepository;
  private final ReservationMapper reservationMapper;
  private final ProfileAuthorizationService profileAuthorizationService;

  @Override
  @Transactional
  public ReservationResponseDTO create(ReservationRequestDTO requestDTO) {
    return create(requestDTO.passengerId(), requestDTO);
  }

  @Override
  @Transactional
  public ReservationResponseDTO create(Long passengerId, ReservationRequestDTO requestDTO) {
    if (requestDTO.passengerId() != null && !requestDTO.passengerId().equals(passengerId)) {
      throw new ForbiddenException("NOT_OWNER", "Passengers can only book seats for themselves");
    }
    log.info("Creating reservation for passenger id {} on trip id {}", passengerId, requestDTO.tripId());
    Passenger passenger = findPassenger(passengerId);
    Trip trip = findTrip(requestDTO.tripId());

    validateTripIsPublished(trip);

    StopPoint boardingStop = findStopPoint(trip, requestDTO.boardingPoint(), "boarding");
    StopPoint dropOffStop = findStopPoint(trip, requestDTO.dropOffPoint(), "drop off");

    validateBoardingBeforeDropOff(boardingStop, dropOffStop);

    BigDecimal segmentPrice = dropOffStop.getPriceFromDeparture()
        .subtract(boardingStop.getPriceFromDeparture());
    BigDecimal amount = segmentPrice
        .multiply(BigDecimal.valueOf(requestDTO.numberOfSeats()))
        .setScale(2, RoundingMode.HALF_UP);

    validateSeatsAvailable(trip, requestDTO.numberOfSeats());
    validateNoDuplicateReservation(passenger, trip);

    Reservation reservation = Reservation.builder()
        .passenger(passenger)
        .trip(trip)
        .boardingPoint(requestDTO.boardingPoint())
        .dropOffPoint(requestDTO.dropOffPoint())
        .numberOfSeats(requestDTO.numberOfSeats())
        .totalAmount(amount)
        .reservationDate(LocalDateTime.now())
        .status(ReservationStatus.CONFIRMED)
        .build();

    reservation = reservationRepository.save(reservation);

    updateTripStatusIfFull(trip);

    log.info("Reservation created with id {}", reservation.getId());
    return reservationMapper.toResponseDTO(reservation);
  }

  @Override
  @Transactional
  public void cancel(Long id, Long passengerId) {
    log.info("Cancelling reservation id {} for passenger id {}", id, passengerId);
    Reservation reservation = reservationRepository.findByIdFetchTrip(id)
        .orElseThrow(() -> {
          log.warn("Reservation not found with id {}", id);
          return new ResourceNotFoundException("Reservation not found with id " + id);
        });

    ensureReservationOwnership(reservation, passengerId);

    if (reservation.getStatus() == ReservationStatus.CANCELLED) {
      throw new BusinessRuleException("ALREADY_CANCELLED",
          "Reservation " + id + " is already cancelled");
    }

    Trip trip = reservation.getTrip();
    LocalDateTime deadline = trip.getDepartureDate().minusHours(24);
    if (LocalDateTime.now().isAfter(deadline)) {
      throw new BusinessRuleException("CANCELLATION_TOO_LATE",
          "Cancellation must be done at least 24 hours before departure", trip.getId(), id);
    }

    reservation.setStatus(ReservationStatus.CANCELLED);
    reservationRepository.save(reservation);

    updateTripStatusIfSeatsAvailable(trip);

    log.info("Reservation {} cancelled", id);
  }

  @Override
  public ReservationResponseDTO findById(Long id) {
    log.debug("Fetching reservation with id {}", id);
    return reservationMapper.toResponseDTO(findEntity(id));
  }

  @Override
  public PaymentDetails findPaymentDetails(Long id) {
    return toPaymentDetails(findEntity(id));
  }

  @Override
  @Transactional(propagation = Propagation.MANDATORY)
  public PaymentDetails lockPaymentDetails(Long id) {
    return toPaymentDetails(reservationRepository.findByIdForUpdate(id)
        .orElseThrow(() -> new ResourceNotFoundException("Reservation not found with id " + id)));
  }

  private PaymentDetails toPaymentDetails(Reservation reservation) {
    return new PaymentDetails(reservation.getPassenger().getId(), reservation.getStatus(),
        reservation.getTotalAmount());
  }

  @Override
  public ReservationResponseDTO findByIdVisibleTo(Long id, Authentication authentication) {
    AuthenticatedProfile profile = profileAuthorizationService.resolveProfile(authentication);
    Reservation reservation = findEntity(id);
    switch (profile.role()) {
      case PASSENGER -> ensureReservationOwnership(reservation, profile.id());
      case DRIVER -> {
        if (!Objects.equals(reservation.getTrip().getDriver().getId(), profile.id())) {
          throw new ForbiddenException("NOT_OWNER", "Reservation is not for one of the driver's trips");
        }
      }
    }
    return reservationMapper.toResponseDTO(reservation);
  }

  @Override
  public List<ReservationResponseDTO> findAll() {
    log.debug("Fetching all reservations");
    return reservationRepository.findAll().stream()
        .map(reservationMapper::toResponseDTO)
        .toList();
  }

  @Override
  public List<ReservationResponseDTO> findAllVisibleTo(Authentication authentication) {
    AuthenticatedProfile profile = profileAuthorizationService.resolveProfile(authentication);
    List<Reservation> reservations = switch (profile.role()) {
      case DRIVER -> reservationRepository.findByTripDriverId(profile.id());
      case PASSENGER -> reservationRepository.findByPassengerId(profile.id());
    };
    return reservations.stream().map(reservationMapper::toResponseDTO).toList();
  }

  @Override
  public Page<ReservationResponseDTO> findPassengerHistoryVisibleTo(Long passengerId,
      Authentication authentication, Pageable pageable) {
    AuthenticatedProfile profile = profileAuthorizationService.resolveProfile(authentication);
    Pageable dateSortedPage = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(),
        Sort.by(Sort.Direction.DESC, "reservationDate"));
    if (profile.role() == UserRole.DRIVER) {
      return reservationRepository.findByPassengerIdAndTripDriverId(passengerId, profile.id(), dateSortedPage)
          .map(reservationMapper::toResponseDTO);
    }
    if (!Objects.equals(profile.id(), passengerId)) {
      throw new ForbiddenException("NOT_OWNER", "Passengers can only view their own reservation history");
    }
    return reservationRepository.findByPassengerId(profile.id(), dateSortedPage)
        .map(reservationMapper::toResponseDTO);
  }

  @Override
  @Transactional
  public ReservationResponseDTO update(Long id, ReservationRequestDTO requestDTO) {
    return update(id, requestDTO.passengerId(), requestDTO);
  }

  @Override
  @Transactional
  public ReservationResponseDTO update(Long id, Long passengerId, ReservationRequestDTO requestDTO) {
    log.info("Updating reservation with id {}", id);
    Reservation reservation = findEntity(id);
    ensureReservationOwnership(reservation, passengerId);
    if (!passengerId.equals(requestDTO.passengerId())) {
      throw new ForbiddenException("NOT_OWNER",
          "Reservation does not belong to passenger " + passengerId);
    }
    Passenger passenger = findPassenger(requestDTO.passengerId());
    Trip trip = findTrip(requestDTO.tripId());
    reservationMapper.updateEntity(reservation, requestDTO, passenger, trip);
    ReservationResponseDTO response = reservationMapper.toResponseDTO(reservationRepository.save(reservation));
    log.info("Reservation updated with id {}", response.id());
    return response;
  }

  @Override
  @Transactional
  public void delete(Long id) {
    Reservation reservation = findEntity(id);
    delete(id, reservation.getPassenger().getId());
  }

  @Override
  @Transactional
  public void delete(Long id, Long passengerId) {
    log.info("Deleting reservation with id {}", id);
    Reservation reservation = findEntity(id);
    ensureReservationOwnership(reservation, passengerId);
    reservationRepository.delete(reservation);
    log.info("Reservation deleted with id {}", id);
  }

  private Reservation findEntity(Long id) {
    return reservationRepository.findById(id)
        .orElseThrow(() -> {
          log.warn("Reservation not found with id {}", id);
          return new ResourceNotFoundException("Reservation not found with id " + id);
        });
  }

  private void ensureReservationOwnership(Reservation reservation, Long passengerId) {
    if (reservation.getPassenger() == null
        || !Objects.equals(reservation.getPassenger().getId(), passengerId)) {
      throw new ForbiddenException("NOT_OWNER",
          "Reservation does not belong to passenger " + passengerId);
    }
  }

  private Passenger findPassenger(Long id) {
    return passengerRepository.findById(id)
        .orElseThrow(() -> {
          log.warn("Passenger not found with id {}", id);
          return new ResourceNotFoundException("Passenger not found with id " + id);
        });
  }

  private Trip findTrip(Long id) {
    return tripRepository.findDetailById(id)
        .orElseThrow(() -> {
          log.warn("Trip not found with id {}", id);
          return new ResourceNotFoundException("Trip not found with id " + id);
        });
  }

  private void validateTripIsPublished(Trip trip) {
    if (trip.getStatus() == TripStatus.FULL) {
      throw new BusinessRuleException("TRIP_FULL",
          "Trip " + trip.getId() + " has no remaining seats", trip.getId(), null);
    }
    if (trip.getStatus() != TripStatus.PUBLISHED) {
      throw new BadRequestException("TRIP_NOT_PUBLISHED",
          "Trip " + trip.getId() + " is not published");
    }
  }

  private StopPoint findStopPoint(Trip trip, String city, String label) {
    return trip.getStopPoints().stream()
        .filter(sp -> sp.getCity().equalsIgnoreCase(city))
        .findFirst()
        .orElseThrow(() -> new BadRequestException("INVALID_" + label.toUpperCase() + "_POINT",
            label + " point " + city + " is not a stop on this trip"));
  }

  private void validateBoardingBeforeDropOff(StopPoint boarding, StopPoint dropOff) {
    if (boarding.getStopOrder() >= dropOff.getStopOrder()) {
      throw new BadRequestException("REVERSED_STOPS",
          "Boarding stop must come before drop off stop");
    }
  }

  private void validateSeatsAvailable(Trip trip, int numberOfSeats) {
    Long confirmedSeats = reservationRepository.sumConfirmedSeatsByTripId(trip.getId());
    long remainingSeats = Math.max(trip.getOfferedSeats() - confirmedSeats, 0);
    if (numberOfSeats > remainingSeats) {
      throw new BusinessRuleException("TRIP_FULL",
          "Not enough seats available. Remaining: " + remainingSeats, trip.getId(), null);
    }
  }

  private void validateNoDuplicateReservation(Passenger passenger, Trip trip) {
    if (reservationRepository.existsByPassengerIdAndTripIdAndStatus(
        passenger.getId(), trip.getId(), ReservationStatus.CONFIRMED)) {
      throw new BusinessRuleException("DUPLICATE_RESERVATION",
          "Passenger " + passenger.getId() + " already has a confirmed reservation on trip " + trip.getId());
    }
  }

  private void updateTripStatusIfFull(Trip trip) {
    Long confirmedSeats = reservationRepository.sumConfirmedSeatsByTripId(trip.getId());
    long remainingSeats = Math.max(trip.getOfferedSeats() - confirmedSeats, 0);
    if (remainingSeats == 0 && trip.getStatus() == TripStatus.PUBLISHED) {
      trip.setStatus(TripStatus.FULL);
      tripRepository.save(trip);
    }
  }

  private void updateTripStatusIfSeatsAvailable(Trip trip) {
    Long confirmedSeats = reservationRepository.sumConfirmedSeatsByTripId(trip.getId());
    long remainingSeats = Math.max(trip.getOfferedSeats() - confirmedSeats, 0);
    if (remainingSeats > 0 && trip.getStatus() == TripStatus.FULL) {
      trip.setStatus(TripStatus.PUBLISHED);
      tripRepository.save(trip);
    }
  }
}
