package org.example.comicbackend.controller;

import org.example.comicbackend.controller.dto.ChapterUnlockResponse;
import org.example.comicbackend.controller.dto.Response.ChapterDetailResponse;
import org.example.comicbackend.controller.dto.Response.ChapterSummaryResponse;
import org.example.comicbackend.security.SecurityUtils;
import org.example.comicbackend.service.ChapterService;
import org.example.comicbackend.service.WalletService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api")
@CrossOrigin(origins = {"http://localhost:5173", "http://localhost:5174", "http://localhost:5175"})
public class ChapterController {

    private final ChapterService chapterService;
    private final WalletService walletService;

    public ChapterController(ChapterService chapterService, WalletService walletService) {
        this.chapterService = chapterService;
        this.walletService = walletService;
    }

    @GetMapping("/stories/{storyId}/chapters")
    public List<ChapterSummaryResponse> getChaptersByStory(@PathVariable Integer storyId) {
        return chapterService.getChaptersByStory(storyId);
    }

    @GetMapping("/chapters/{id}")
    public ResponseEntity<ChapterDetailResponse> getChapterById(@PathVariable Integer id) {
        ChapterDetailResponse response = chapterService.getChapterDetail(id);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/chapters/{id}/unlock")
    public ResponseEntity<ChapterUnlockResponse> unlockChapter(@PathVariable Integer id) {
        Integer userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Vui lòng đăng nhập để mở khóa chương."));
        boolean isAdmin = SecurityUtils.isAdmin();
        ChapterUnlockResponse response = walletService.unlockChapter(userId, id, isAdmin);
        return ResponseEntity.ok(response);
    }
}
