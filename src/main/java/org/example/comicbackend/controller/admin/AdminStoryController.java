package org.example.comicbackend.controller.admin;

import org.example.comicbackend.controller.dto.StoryRequest;
import org.example.comicbackend.entity.Category;
import org.example.comicbackend.entity.Story;
import org.example.comicbackend.repository.CategoryRepository;
import org.example.comicbackend.repository.StoryRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.text.Normalizer;
import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Pattern;

@RestController
@RequestMapping("/api/admin/stories")
@PreAuthorize("hasRole('ADMIN')")
@CrossOrigin(origins = {"http://localhost:5173", "http://localhost:5174", "http://localhost:5175"})
public class AdminStoryController {

    private final StoryRepository storyRepository;
    private final CategoryRepository categoryRepository;

    public AdminStoryController(StoryRepository storyRepository, CategoryRepository categoryRepository) {
        this.storyRepository = storyRepository;
        this.categoryRepository = categoryRepository;
    }

    @GetMapping
    public List<Story> getAll(@RequestParam(required = false) String keyword) {
        if (keyword != null && !keyword.isBlank()) {
            return storyRepository.findByTitleContainingIgnoreCase(keyword);
        }
        return storyRepository.findAll();
    }

    @GetMapping("/{id}")
    public ResponseEntity<Story> getById(@PathVariable Integer id) {
        return storyRepository.findById(id)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PostMapping
    public ResponseEntity<Story> create(@RequestBody StoryRequest request) {
        Story story = new Story();
        applyRequest(story, request);
        story.setCreatedAt(LocalDateTime.now());
        story.setUpdatedAt(LocalDateTime.now());
        story.setViewCount(0);
        Story saved = storyRepository.save(story);
        return new ResponseEntity<>(saved, HttpStatus.CREATED);
    }

    @PutMapping("/{id}")
    public ResponseEntity<Story> update(@PathVariable Integer id, @RequestBody StoryRequest request) {
        return storyRepository.findById(id)
                .map(story -> {
                    applyRequest(story, request);
                    story.setUpdatedAt(LocalDateTime.now());
                    return ResponseEntity.ok(storyRepository.save(story));
                })
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PutMapping("/{id}/toggle-visibility")
    public ResponseEntity<?> toggleVisibility(@PathVariable Integer id) {
        return storyRepository.findById(id)
                .map(story -> {
                    story.setHiddenByAdmin(!Boolean.TRUE.equals(story.getHiddenByAdmin()));
                    storyRepository.save(story);
                    boolean hidden = story.getHiddenByAdmin();
                    return ResponseEntity.ok(java.util.Map.of(
                            "message", hidden ? "Đã ẩn truyện." : "Đã hiển thị lại truyện.",
                            "hiddenByAdmin", hidden));
                })
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Integer id) {
        if (!storyRepository.existsById(id)) {
            return ResponseEntity.notFound().build();
        }
        storyRepository.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    private void applyRequest(Story story, StoryRequest request) {
        if (story.getSlug() == null || !Objects.equals(story.getTitle(), request.getTitle())) {
            story.setSlug(toSlug(request.getTitle()));
        }
        story.setTitle(request.getTitle());
        story.setAuthor(request.getAuthor());
        story.setDescription(request.getDescription());
        story.setCoverImageUrl(request.getCoverImageUrl());
        story.setStatus(request.getStatus() != null ? request.getStatus() : "Đang ra");

        if (request.getCategoryIds() != null && !request.getCategoryIds().isEmpty()) {
            List<Category> categoryList = categoryRepository.findAllById(request.getCategoryIds());

            story.setCategories(categoryList);

            for (Category cat : categoryList) {
                if (cat.getStories() == null) {
                    cat.setStories(new ArrayList<>());
                }
                if (!cat.getStories().contains(story)) {
                    cat.getStories().add(story);
                }
            }
        } else {
            story.setCategories(new ArrayList<>());
        }
    }

    private String toSlug(String title) {
        if (title == null) return null;
        String noAccent = Normalizer.normalize(title, Normalizer.Form.NFD);
        noAccent = Pattern.compile("\\p{InCombiningDiacriticalMarks}+").matcher(noAccent).replaceAll("");
        String slug = noAccent.toLowerCase()
                .replace("đ", "d")
                .replaceAll("[^a-z0-9\\s-]", "")
                .trim()
                .replaceAll("\\s+", "-");
        return slug + "-" + (System.currentTimeMillis() % 100000);
    }
}
