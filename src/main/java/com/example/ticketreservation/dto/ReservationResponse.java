
package com.example.ticketreservation.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class ReservationResponse {

    private String id;
    private String reservationCode;
    private String customer;
    private String eventId;
    private int seats;
    private double amount;
    private String status;
}
