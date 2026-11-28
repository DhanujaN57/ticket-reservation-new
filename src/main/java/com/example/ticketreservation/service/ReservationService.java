
package com.example.ticketreservation.service;

import com.example.ticketreservation.dto.ReservationRequest;
import com.example.ticketreservation.dto.ReservationResponse;
import com.example.ticketreservation.exception.ApiException;
import com.example.ticketreservation.model.Event;
import com.example.ticketreservation.model.Reservation;
import com.example.ticketreservation.model.ReservationStatus;
import com.example.ticketreservation.repository.EventRepository;
import com.example.ticketreservation.repository.ReservationRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
public class ReservationService {

    private final ReservationRepository reservationRepository;
    private final EventRepository eventRepository;
    private final EventService eventService;

    public ReservationService(
            ReservationRepository reservationRepository,
            EventRepository eventRepository,
            EventService eventService) {
        this.reservationRepository = reservationRepository;
        this.eventRepository = eventRepository;
        this.eventService = eventService;
    }

    public ReservationResponse bookReservation(
            ReservationRequest request, String customer) {

        Event event = eventRepository.findById(request.getEventId())
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "Event not found"
                ));

        eventService.takeSeats(event.getId(), request.getSeats());

        Reservation reservation = new Reservation();

        reservation.setReservationCode(
                "TKT-" + UUID.randomUUID()
                        .toString()
                        .substring(0, 8)
                        .toUpperCase()
        );

        reservation.setCustomer(customer);
        reservation.setEventId(event.getId());
        reservation.setSeats(request.getSeats());
        reservation.setAmount(
                event.getTicketPrice() * request.getSeats()
        );
        reservation.setStatus(ReservationStatus.CONFIRMED);

        return toResponse(reservationRepository.save(reservation));
    }

    public List<ReservationResponse> getMyReservations(String customer) {

        return reservationRepository.findByCustomer(customer)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    public List<ReservationResponse> getAllReservations() {

        return reservationRepository.findAll()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    public List<ReservationResponse> getOrganizerReservations(
            String organizer) {

        List<Event> events = eventRepository.findByOrganizer(organizer);

        return events.stream()
                .flatMap(event ->
                        reservationRepository.findByEventId(event.getId())
                                .stream())
                .map(this::toResponse)
                .toList();
    }

    // Update reservation
    public ReservationResponse updateReservation(
            String reservationId,
            int newSeats,
            String username,
            boolean isAdmin) {

        if (newSeats < 1 || newSeats > 10) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "You can reserve between 1 and 10 seats"
            );
        }

        Reservation reservation =
                reservationRepository.findById(reservationId)
                        .orElseThrow(() -> new ApiException(
                                HttpStatus.NOT_FOUND,
                                "Reservation not found"
                        ));

        if (!isAdmin &&
                !reservation.getCustomer().equals(username)) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "You cannot update another customer's reservation"
            );
        }

        if (reservation.getStatus() == ReservationStatus.CANCELLED) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "Cannot update a cancelled reservation"
            );
        }

        int oldSeats = reservation.getSeats();
        int difference = newSeats - oldSeats;

        Event event = eventRepository.findById(reservation.getEventId())
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "Event not found"
                ));

        if (difference > 0) {
            eventService.takeSeats(event.getId(), difference);
        } else if (difference < 0) {
            eventService.releaseSeats(event.getId(), -difference);
        }

        reservation.setSeats(newSeats);
        reservation.setAmount(event.getTicketPrice() * newSeats);

        return toResponse(reservationRepository.save(reservation));
    }

    public void cancelReservation(
            String reservationId, String username, boolean isAdmin) {

        Reservation reservation =
                reservationRepository.findById(reservationId)
                        .orElseThrow(() -> new ApiException(
                                HttpStatus.NOT_FOUND,
                                "Reservation not found"
                        ));

        if (!isAdmin &&
                !reservation.getCustomer().equals(username)) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "You cannot cancel another customer's reservation"
            );
        }

        if (reservation.getStatus() == ReservationStatus.CANCELLED) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "Reservation is already cancelled"
            );
        }

        eventService.releaseSeats(
                reservation.getEventId(),
                reservation.getSeats()
        );

        reservation.setStatus(ReservationStatus.CANCELLED);

        reservationRepository.save(reservation);
    }

    private ReservationResponse toResponse(Reservation reservation) {

        return new ReservationResponse(
                reservation.getId(),
                reservation.getReservationCode(),
                reservation.getCustomer(),
                reservation.getEventId(),
                reservation.getSeats(),
                reservation.getAmount(),
                reservation.getStatus().name()
        );
    }
}
