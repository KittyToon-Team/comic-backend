package org.example.comicbackend.controller.dto;

import lombok.Data;

@Data
public class AdminAdjustPointsRequest {
    private Integer amount;
    private String note;
}
