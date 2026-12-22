package org.example.comicbackend.controller.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class CreateTopupOrderResponse {
    private Integer orderId;
    private String packageId;
    private Integer amountVnd;
    private Integer points;
    private String status;
    private String provider;
    private String paymentUrl;
}
