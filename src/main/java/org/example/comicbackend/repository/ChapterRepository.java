package org.example.comicbackend.repository;

import org.example.comicbackend.entity.Chapter;
import org.example.comicbackend.entity.Story;
import org.springframework.data.jpa.repository.JpaRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface ChapterRepository extends JpaRepository<Chapter, Integer> {
    long countByStory_Id(Integer storyId);

    List<Chapter> findByStoryOrderByChapterNumberAsc(Story story);

    List<Chapter> findByStory_IdOrderByChapterNumberDesc(Integer storyId);

    boolean existsByStory_IdAndChapterNumber(Integer storyId, BigDecimal chapterNumber);

    boolean existsByStory_IdAndChapterNumberAndIdNot(Integer storyId, BigDecimal chapterNumber, Integer id);

    Optional<Chapter> findFirstByStory_IdAndChapterNumberLessThanOrderByChapterNumberDesc(
            Integer storyId, BigDecimal chapterNumber);

    Optional<Chapter> findFirstByStory_IdAndChapterNumberGreaterThanOrderByChapterNumberAsc(
            Integer storyId, BigDecimal chapterNumber);
}
