package org.example.comicbackend.controller.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ChapterUnlockResponse {
    private Integer chapterId;
    private boolean unlocked;
    private boolean alreadyUnlocked;
    private Integer pointsSpent;
    private Integer remainingPoints;
    private String message;
}
