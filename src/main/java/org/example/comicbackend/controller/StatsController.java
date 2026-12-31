package org.example.comicbackend.controller;

import org.example.comicbackend.entity.Story;
import org.example.comicbackend.repository.ChapterRepository;
import org.example.comicbackend.repository.CommentRepository;
import org.example.comicbackend.repository.FavoriteRepository;
import org.example.comicbackend.repository.StoryRepository;
import org.example.comicbackend.repository.UserRepository;
import org.example.comicbackend.security.SecurityUtils;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class StatsController {

    private final StoryRepository storyRepository;
    private final ChapterRepository chapterRepository;
    private final CommentRepository commentRepository;
    private final FavoriteRepository favoriteRepository;
    private final UserRepository userRepository;

    public StatsController(StoryRepository storyRepository, ChapterRepository chapterRepository,
                           CommentRepository commentRepository, FavoriteRepository favoriteRepository,
                           UserRepository userRepository) {
        this.storyRepository = storyRepository;
        this.chapterRepository = chapterRepository;
        this.commentRepository = commentRepository;
        this.favoriteRepository = favoriteRepository;
        this.userRepository = userRepository;
    }

    @GetMapping("/stories/{id}/stats")
    public ResponseEntity<Map<String, Object>> storyStats(@PathVariable Integer id) {
        Story story = storyRepository.findById(id)
                .filter(s -> !s.isHidden() || SecurityUtils.isAdmin())
                .orElse(null);
        if (story == null) {
            return ResponseEntity.notFound().build();
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("views", story.getViewCount() == null ? 0 : story.getViewCount());
        result.put("chapters", chapterRepository.countByStory_Id(id));
        result.put("favorites", favoriteRepository.countByStory_Id(id));
        result.put("comments", commentRepository.countByStory_Id(id));
        return ResponseEntity.ok(result);
    }

    @GetMapping("/admin/stats")
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String, Object> dashboardStats() {
        List<Story> stories = storyRepository.findAll();
        long totalViews = stories.stream()
                .mapToLong(s -> s.getViewCount() == null ? 0 : s.getViewCount())
                .sum();
        List<Map<String, Object>> topStories = stories.stream()
                .sorted(Comparator.comparingInt((Story s) -> s.getViewCount() == null ? 0 : s.getViewCount()).reversed())
                .limit(10)
                .map(s -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("id", s.getId());
                    item.put("title", s.getTitle());
                    item.put("views", s.getViewCount() == null ? 0 : s.getViewCount());
                    item.put("chapters", chapterRepository.countByStory_Id(s.getId()));
                    item.put("favorites", favoriteRepository.countByStory_Id(s.getId()));
                    return item;
                })
                .toList();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("stories", stories.size());
        result.put("chapters", chapterRepository.count());
        result.put("users", userRepository.count());
        result.put("comments", commentRepository.count());
        result.put("views", totalViews);
        result.put("topStories", topStories);
        return result;
    }
}
