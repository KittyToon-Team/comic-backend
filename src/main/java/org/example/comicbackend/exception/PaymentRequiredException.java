package org.example.comicbackend.exception;

import lombok.Getter;

import java.math.BigDecimal;

@Getter
public class PaymentRequiredException extends RuntimeException {

    private final Integer chapterId;
    private final Integer price;
    private final Integer currentPoints;
    private final Integer storyId;
    private final String storyTitle;
    private final BigDecimal chapterNumber;
    private final String chapterTitle;

    public PaymentRequiredException(String message, Integer chapterId, Integer price, Integer currentPoints) {
        this(message, chapterId, price, currentPoints, null, null, null, null);
    }

    public PaymentRequiredException(String message,
                                    Integer chapterId,
                                    Integer price,
                                    Integer currentPoints,
                                    Integer storyId,
                                    String storyTitle,
                                    BigDecimal chapterNumber,
                                    String chapterTitle) {
        super(message);
        this.chapterId = chapterId;
        this.price = price;
        this.currentPoints = currentPoints;
        this.storyId = storyId;
        this.storyTitle = storyTitle;
        this.chapterNumber = chapterNumber;
        this.chapterTitle = chapterTitle;
    }
}
