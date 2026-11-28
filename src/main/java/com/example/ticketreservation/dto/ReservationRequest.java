
package com.example.ticketreservation.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class ReservationRequest {

    @NotBlank
    private String eventId;

    @Min(1)
    private int seats;
}
