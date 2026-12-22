package org.example.comicbackend.controller.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class TopupConfirmResponse {
    private Integer orderId;
    private String status;
    private Integer pointsCredited;
    private Integer points;
    private boolean alreadyProcessed;
    private LocalDateTime paidAt;
    private String message;
}
