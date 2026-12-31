package org.example.comicbackend.controller.admin;

import org.example.comicbackend.entity.Chapter;
import org.example.comicbackend.entity.ChapterImage;
import org.example.comicbackend.entity.Story;
import org.example.comicbackend.repository.ChapterImageRepository;
import org.example.comicbackend.repository.ChapterRepository;
import org.example.comicbackend.repository.ChapterUnlockRepository;
import org.example.comicbackend.repository.StoryRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
@CrossOrigin(origins = {"http://localhost:5173", "http://localhost:5174", "http://localhost:5175"})
public class AdminChapterController {

    private final ChapterRepository chapterRepository;
    private final StoryRepository storyRepository;
    private final ChapterImageRepository chapterImageRepository;
    private final ChapterUnlockRepository chapterUnlockRepository;

    public AdminChapterController(ChapterRepository chapterRepository,
                                  StoryRepository storyRepository,
                                  ChapterImageRepository chapterImageRepository,
                                  ChapterUnlockRepository chapterUnlockRepository) {
        this.chapterRepository = chapterRepository;
        this.storyRepository = storyRepository;
        this.chapterImageRepository = chapterImageRepository;
        this.chapterUnlockRepository = chapterUnlockRepository;
    }

    @GetMapping("/stories/{storyId}/chapters")
    @Transactional(readOnly = true)
    public List<Map<String, Object>> getChaptersByStory(@PathVariable Integer storyId) {
        if (!storyRepository.existsById(storyId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy truyện.");
        }

        return chapterRepository.findByStory_IdOrderByChapterNumberDesc(storyId).stream()
                .map(this::toAdminSummary)
                .toList();
    }

    @PostMapping("/chapters")
    @Transactional
    public ResponseEntity<Map<String, Object>> createChapter(@RequestBody Map<String, Object> payload) {
        Integer storyId = readInteger(payload, "storyId");
        BigDecimal chapterNumber = readChapterNumber(payload);
        Integer price = readPrice(payload);
        Integer accessType = normalizeAccessType(readInteger(payload, "accessType"), price);
        String title = Objects.toString(payload.get("title"), null);
        List<String> imageUrls = readImageUrls(payload);

        if (storyId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Vui lòng chọn truyện.");
        }
        if (!storyRepository.existsById(storyId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy truyện.");
        }
        if (chapterRepository.existsByStory_IdAndChapterNumber(storyId, chapterNumber)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Số chương này đã tồn tại trong truyện.");
        }

        Story story = storyRepository.findById(storyId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy truyện."));

        Chapter chapter = new Chapter();
        chapter.setStory(story);
        chapter.setChapterNumber(chapterNumber);
        chapter.setTitle(title);
        chapter.setAccessType(accessType);
        chapter.setPrice(price);
        chapter.setViewCount(0);
        chapter.setCreatedAt(LocalDateTime.now());

        Chapter saved = chapterRepository.save(chapter);
        replaceImages(saved, imageUrls);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(Map.of("message", "Tạo chương mới thành công!", "id", saved.getId()));
    }

    @GetMapping("/chapters/{id}")
    @Transactional(readOnly = true)
    public Map<String, Object> getChapterById(@PathVariable Integer id) {
        Chapter chapter = chapterRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy chương truyện."));

        Map<String, Object> result = toAdminSummary(chapter);
        result.put("story", Map.of("id", chapter.getStory().getId()));
        result.put("images", chapterImageRepository.findByChapterIdOrderByImageOrderAsc(id).stream()
                .map(image -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("id", image.getId());
                    item.put("imageUrl", image.getImageUrl());
                    item.put("imageOrder", image.getImageOrder());
                    return item;
                }).toList());
        return result;
    }

    @PutMapping("/chapters/{id}")
    @Transactional
    public Map<String, Object> updateChapter(@PathVariable Integer id, @RequestBody Map<String, Object> payload) {
        Chapter chapter = chapterRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy chương để cập nhật."));

        BigDecimal chapterNumber = readChapterNumber(payload);
        Integer price = readPrice(payload);
        Integer accessType = normalizeAccessType(readInteger(payload, "accessType"), price);

        if (chapterRepository.existsByStory_IdAndChapterNumberAndIdNot(
                chapter.getStory().getId(), chapterNumber, id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Số chương này đã được sử dụng trong truyện.");
        }

        chapter.setChapterNumber(chapterNumber);
        chapter.setTitle(Objects.toString(payload.get("title"), null));
        chapter.setAccessType(accessType);
        chapter.setPrice(price);
        chapterRepository.save(chapter);

        if (payload.containsKey("imageUrls")) {
            replaceImages(chapter, readImageUrls(payload));
        }

        return Map.of("message", "Cập nhật chương thành công!");
    }

    @DeleteMapping("/chapters/{id}")
    @Transactional
    public ResponseEntity<Map<String, Object>> deleteChapter(@PathVariable Integer id) {
        Chapter chapter = chapterRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy chương để xóa."));

        if (chapterUnlockRepository.existsByChapter_Id(id)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Không thể xóa chương đã có người mở khóa. Hãy chuyển chương sang trạng thái không công khai thay vì xóa để giữ lịch sử giao dịch."
            );
        }

        chapterRepository.delete(chapter);
        return ResponseEntity.ok(Map.of("message", "Đã xóa chương thành công!"));
    }

    private Map<String, Object> toAdminSummary(Chapter chapter) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("id", chapter.getId());
        item.put("chapterNumber", chapter.getChapterNumber());
        item.put("title", chapter.getTitle());
        item.put("accessType", chapter.getAccessType() != null ? chapter.getAccessType() : 0);
        item.put("price", chapter.getPrice() != null ? chapter.getPrice() : 0);
        item.put("viewCount", chapter.getViewCount() != null ? chapter.getViewCount() : 0);
        item.put("createdAt", chapter.getCreatedAt());
        return item;
    }

    private void replaceImages(Chapter chapter, List<String> imageUrls) {
        chapterImageRepository.deleteByChapterId(chapter.getId());
        for (int i = 0; i < imageUrls.size(); i++) {
            ChapterImage image = new ChapterImage();
            image.setChapter(chapter);
            image.setImageUrl(imageUrls.get(i));
            image.setImageOrder(i + 1);
            chapterImageRepository.save(image);
        }
    }

    private Integer readInteger(Map<String, Object> payload, String key) {
        Object value = payload.get(key);
        if (value == null) return null;
        try {
            return value instanceof Number number ? number.intValue() : Integer.valueOf(value.toString());
        } catch (NumberFormatException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Giá trị " + key + " không hợp lệ.");
        }
    }

    private BigDecimal readChapterNumber(Map<String, Object> payload) {
        Object raw = payload.get("chapterNumber");
        try {
            BigDecimal number = new BigDecimal(Objects.toString(raw, ""));
            if (number.compareTo(BigDecimal.ZERO) <= 0) throw new NumberFormatException();
            return number.stripTrailingZeros();
        } catch (NumberFormatException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Số chương phải lớn hơn 0.");
        }
    }

    private Integer readPrice(Map<String, Object> payload) {
        Object raw = payload.get("price");
        try {
            int price = raw == null ? 0 : new BigDecimal(raw.toString()).intValueExact();
            if (price < 0) throw new ArithmeticException();
            return price;
        } catch (NumberFormatException | ArithmeticException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Giá point phải là số nguyên không âm.");
        }
    }

    private Integer normalizeAccessType(Integer accessType, Integer price) {
        if (price != null && price > 0) return 2;
        if (accessType == null || accessType < 0 || accessType > 2) return 0;
        return accessType == 2 ? 0 : accessType;
    }

    private List<String> readImageUrls(Map<String, Object> payload) {
        Object raw = payload.get("imageUrls");
        if (raw == null) return List.of();
        if (!(raw instanceof List<?> values)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Danh sách ảnh không hợp lệ.");
        }
        List<String> urls = new ArrayList<>();
        for (Object value : values) {
            if (value == null || value.toString().isBlank()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Đường dẫn ảnh không được để trống.");
            }
            urls.add(value.toString().trim());
        }
        return urls;
    }
}
