
package com.example.ticketreservation.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class EventRequest {

    @NotBlank
    private String name;

    private String description;

    @NotBlank
    private String venue;

    @NotNull
    private LocalDateTime eventDate;

    @Min(1)
    private int totalSeats;

    @Min(0)
    private double ticketPrice;
}
