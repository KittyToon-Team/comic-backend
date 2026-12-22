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
public class PointTransactionResponse {
    private Integer id;
    private String type;
    private Integer amount;
    private String ref;
    private String note;
    private LocalDateTime createdAt;
}
