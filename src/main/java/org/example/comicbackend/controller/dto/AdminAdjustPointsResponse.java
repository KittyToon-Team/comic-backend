package org.example.comicbackend.controller.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class AdminAdjustPointsResponse {
    private Integer userId;
    private String username;
    private Integer adjustedAmount;
    private Integer points;
    private Integer transactionId;
    private String message;
}
