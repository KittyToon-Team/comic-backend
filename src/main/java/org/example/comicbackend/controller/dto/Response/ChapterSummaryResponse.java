package org.example.comicbackend.controller.dto.Response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ChapterSummaryResponse {
    private Integer id;
    private BigDecimal chapterNumber;
    private String title;
    private Integer accessType;
    private Integer price;
    private Integer viewCount;
    private boolean unlocked;
    private LocalDateTime createdAt;
}
