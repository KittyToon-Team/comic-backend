package org.example.comicbackend.repository;

import org.example.comicbackend.entity.ChapterUnlock;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ChapterUnlockRepository extends JpaRepository<ChapterUnlock, Integer> {

    boolean existsByUser_IdAndChapter_Id(Integer userId, Integer chapterId);

    boolean existsByChapter_Id(Integer chapterId);

    List<ChapterUnlock> findByUser_IdAndChapter_Story_Id(Integer userId, Integer storyId);
}
