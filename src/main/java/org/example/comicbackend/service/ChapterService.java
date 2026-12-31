package org.example.comicbackend.service;

import org.example.comicbackend.controller.dto.Response.ChapterDetailResponse;
import org.example.comicbackend.controller.dto.Response.ChapterSummaryResponse;
import org.example.comicbackend.entity.Chapter;
import org.example.comicbackend.entity.ChapterImage;
import org.example.comicbackend.entity.Story;
import org.example.comicbackend.entity.User;
import org.example.comicbackend.exception.PaymentRequiredException;
import org.example.comicbackend.repository.ChapterImageRepository;
import org.example.comicbackend.repository.ChapterRepository;
import org.example.comicbackend.repository.ChapterUnlockRepository;
import org.example.comicbackend.repository.StoryRepository;
import org.example.comicbackend.repository.UserRepository;
import org.example.comicbackend.security.SecurityUtils;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class ChapterService {

    public static final int ACCESS_PUBLIC = 0;
    public static final int ACCESS_LOGIN_REQUIRED = 1;
    public static final int ACCESS_PAID = 2;

    private final ChapterRepository chapterRepository;
    private final StoryRepository storyRepository;
    private final ChapterImageRepository chapterImageRepository;
    private final ChapterUnlockRepository chapterUnlockRepository;
    private final UserRepository userRepository;

    public ChapterService(ChapterRepository chapterRepository,
                          StoryRepository storyRepository,
                          ChapterImageRepository chapterImageRepository,
                          ChapterUnlockRepository chapterUnlockRepository,
                          UserRepository userRepository) {
        this.chapterRepository = chapterRepository;
        this.storyRepository = storyRepository;
        this.chapterImageRepository = chapterImageRepository;
        this.chapterUnlockRepository = chapterUnlockRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<ChapterSummaryResponse> getChaptersByStory(Integer storyId) {
        Optional<Story> story = storyRepository.findById(storyId);
        if (story.isEmpty() || (story.get().isHidden() && !SecurityUtils.isAdmin())) {
            return List.of();
        }

        List<Chapter> chapters = chapterRepository.findByStoryOrderByChapterNumberAsc(story.get());
        boolean isAdmin = SecurityUtils.isAdmin();
        Optional<Integer> currentUserId = SecurityUtils.getCurrentUserId();

        Set<Integer> unlockedIds = currentUserId
                .map(uid -> chapterUnlockRepository.findByUser_IdAndChapter_Story_Id(uid, storyId).stream()
                        .map(u -> u.getChapter().getId())
                        .collect(Collectors.toSet()))
                .orElse(Collections.emptySet());

        return chapters.stream()
                .map(ch -> {
                    int price = ch.getPrice() != null ? ch.getPrice() : 0;
                    boolean unlocked = isAdmin || price <= 0 || unlockedIds.contains(ch.getId());
                    return ChapterSummaryResponse.builder()
                            .id(ch.getId())
                            .chapterNumber(ch.getChapterNumber())
                            .title(ch.getTitle())
                            .accessType(ch.getAccessType() != null ? ch.getAccessType() : ACCESS_PUBLIC)
                            .price(price)
                            .viewCount(ch.getViewCount() != null ? ch.getViewCount() : 0)
                            .unlocked(unlocked)
                            .createdAt(ch.getCreatedAt())
                            .build();
                })
                .toList();
    }

    @Transactional
    public ChapterDetailResponse getChapterDetail(Integer id) {
        Chapter chapter = chapterRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy chương truyện"));

        Integer storyId = chapter.getStory().getId();
        String storyTitle = chapter.getStory().getTitle();

        Optional<Integer> currentUserIdOpt = SecurityUtils.getCurrentUserId();
        boolean isAdmin = SecurityUtils.isAdmin();

        if (chapter.getStory().isHidden() && !isAdmin) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy chương truyện");
        }

        int accessType = chapter.getAccessType() != null ? chapter.getAccessType() : ACCESS_PUBLIC;
        int price = chapter.getPrice() != null ? chapter.getPrice() : 0;
        boolean hasAccess = false;
        boolean unlocked = false;
        String message = null;

        if (isAdmin) {
            hasAccess = true;
            unlocked = true;
        } else if (price > 0) {
            if (currentUserIdOpt.isEmpty()) {
                throw new PaymentRequiredException(
                        "Chương trả phí (" + price + " point). Vui lòng đăng nhập để mở khóa.",
                        chapter.getId(),
                        price,
                        0,
                        storyId,
                        storyTitle,
                        chapter.getChapterNumber(),
                        chapter.getTitle()
                );
            }
            Integer userId = currentUserIdOpt.get();
            if (chapterUnlockRepository.existsByUser_IdAndChapter_Id(userId, id)) {
                hasAccess = true;
                unlocked = true;
            } else {
                int currentBalance = userRepository.findById(userId)
                        .map(User::getPoints)
                        .orElse(0);
                throw new PaymentRequiredException(
                        "Bạn cần " + price + " point để mở khóa chương này.",
                        chapter.getId(),
                        price,
                        currentBalance,
                        storyId,
                        storyTitle,
                        chapter.getChapterNumber(),
                        chapter.getTitle()
                );
            }
        } else if (accessType == ACCESS_LOGIN_REQUIRED) {
            if (currentUserIdOpt.isPresent()) {
                hasAccess = true;
                unlocked = true;
            } else {
                hasAccess = false;
                message = "Chương này yêu cầu đăng nhập tài khoản để đọc.";
            }
        } else {
            hasAccess = true;
            unlocked = true;
        }

        List<String> imageUrls;
        if (hasAccess) {
            chapter.setViewCount((chapter.getViewCount() == null ? 0 : chapter.getViewCount()) + 1);
            chapterRepository.save(chapter);

            List<ChapterImage> images = chapterImageRepository.findByChapterIdOrderByImageOrderAsc(id);
            imageUrls = images.stream()
                    .map(ChapterImage::getImageUrl)
                    .collect(Collectors.toList());
        } else {
            // BẢO MẬT: Tuyệt đối không trả URL ảnh khi không có quyền đọc
            imageUrls = Collections.emptyList();
        }

        ChapterDetailResponse response = ChapterDetailResponse.builder()
                .id(chapter.getId())
                .chapterNumber(chapter.getChapterNumber())
                .title(chapter.getTitle())
                .accessType(accessType)
                .price(price)
                .unlocked(unlocked)
                .viewCount(chapter.getViewCount())
                .hasAccess(hasAccess)
                .message(message)
                .images(imageUrls)
                .storyId(storyId)
                .storyTitle(storyTitle)
                .build();

        chapterRepository.findFirstByStory_IdAndChapterNumberLessThanOrderByChapterNumberDesc(
                storyId, chapter.getChapterNumber()
        ).ifPresent(prev -> {
            response.setPrevChapterId(prev.getId());
            response.setPrevChapterNumber(prev.getChapterNumber());
        });

        chapterRepository.findFirstByStory_IdAndChapterNumberGreaterThanOrderByChapterNumberAsc(
                storyId, chapter.getChapterNumber()
        ).ifPresent(next -> {
            response.setNextChapterId(next.getId());
            response.setNextChapterNumber(next.getChapterNumber());
        });

        return response;
    }
}
