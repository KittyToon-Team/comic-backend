package org.example.comicbackend.controller.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class TopupPackageDto {
    private String id;
    private String name;
    private Integer amountVnd;
    private Integer points;
    private Integer bonusPercent;
}
