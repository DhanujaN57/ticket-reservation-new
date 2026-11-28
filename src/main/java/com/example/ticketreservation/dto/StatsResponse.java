
package com.example.ticketreservation.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class StatsResponse {

    private long totalUsers;
    private long totalEvents;
    private long ticketsSold;
    private double totalRevenue;
}
