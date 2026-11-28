
package com.example.ticketreservation.service;

import com.example.ticketreservation.dto.EventRequest;
import com.example.ticketreservation.dto.EventResponse;
import com.example.ticketreservation.exception.ApiException;
import com.example.ticketreservation.model.Event;
import com.example.ticketreservation.repository.EventRepository;

import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class EventService {

    private final EventRepository eventRepository;
    private final MongoTemplate mongoTemplate;

    public EventService(
            EventRepository eventRepository,
            MongoTemplate mongoTemplate) {
        this.eventRepository = eventRepository;
        this.mongoTemplate = mongoTemplate;
    }

    public EventResponse createEvent(EventRequest request, String organizer) {

        Event event = new Event();
        event.setName(request.getName());
        event.setDescription(request.getDescription());
        event.setVenue(request.getVenue());
        event.setEventDate(request.getEventDate());
        event.setTotalSeats(request.getTotalSeats());
        event.setAvailableSeats(request.getTotalSeats());
        event.setTicketPrice(request.getTicketPrice());
        event.setOrganizer(organizer);

        return toResponse(eventRepository.save(event));
    }

    public List<EventResponse> getAllEvents() {
        return eventRepository.findAll()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    public EventResponse getEventById(String id) {
        Event event = findEvent(id);
        return toResponse(event);
    }

    public List<EventResponse> getMyEvents(String organizer) {
        return eventRepository.findByOrganizer(organizer)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    public EventResponse updateEvent(
            String id, EventRequest request, String username, boolean isAdmin) {

        Event event = findEvent(id);

        if (!isAdmin && !event.getOrganizer().equals(username)) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "You cannot edit another organizer's event"
            );
        }

        event.setName(request.getName());
        event.setDescription(request.getDescription());
        event.setVenue(request.getVenue());
        event.setEventDate(request.getEventDate());
        event.setTotalSeats(
                event.getAvailableSeats()
                        + (event.getTotalSeats() - event.getAvailableSeats())
        );
        event.setTicketPrice(request.getTicketPrice());

        return toResponse(eventRepository.save(event));
    }

    public void deleteEvent(String id) {
        Event event = findEvent(id);

        eventRepository.delete(event);
    }

    public void takeSeats(String eventId, int seats) {

        Query query = new Query(
                Criteria.where("id").is(eventId)
                        .and("availableSeats").gte(seats)
        );

        Update update = new Update()
                .inc("availableSeats", -seats);

        Event updatedEvent = mongoTemplate.findAndModify(
                query,
                update,
                Event.class
        );

        if (updatedEvent == null) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "Event not found or insufficient seats available"
            );
        }
    }

    public void releaseSeats(String eventId, int seats) {

        Query query = new Query(
                Criteria.where("id").is(eventId)
                        .and("availableSeats")
                        .lte(Integer.MAX_VALUE - seats)
        );

        Update update = new Update()
                .inc("availableSeats", seats);

        Event updatedEvent = mongoTemplate.findAndModify(
                query,
                update,
                Event.class
        );

        if (updatedEvent == null) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "Unable to release seats"
            );
        }
    }

    private Event findEvent(String id) {
        return eventRepository.findById(id)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "Event not found"
                ));
    }

    private EventResponse toResponse(Event event) {
        return new EventResponse(
                event.getId(),
                event.getName(),
                event.getDescription(),
                event.getVenue(),
                event.getEventDate(),
                event.getTotalSeats(),
                event.getAvailableSeats(),
                event.getTicketPrice(),
                event.getOrganizer()
        );
    }
}
