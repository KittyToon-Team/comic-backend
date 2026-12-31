package org.example.comicbackend.service;

import org.example.comicbackend.config.TopupPackageProperties;
import org.example.comicbackend.config.TopupPackageProperties.TopupPackageConfig;
import org.example.comicbackend.controller.dto.*;
import org.example.comicbackend.entity.*;
import org.example.comicbackend.exception.PaymentRequiredException;
import org.example.comicbackend.payment.PaymentGateway;
import org.example.comicbackend.payment.PaymentInitResult;
import org.example.comicbackend.repository.ChapterRepository;
import org.example.comicbackend.repository.ChapterUnlockRepository;
import org.example.comicbackend.repository.PointTransactionRepository;
import org.example.comicbackend.repository.TopupOrderRepository;
import org.example.comicbackend.repository.UserRepository;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class WalletService {

    private final UserRepository userRepository;
    private final ChapterRepository chapterRepository;
    private final TopupOrderRepository topupOrderRepository;
    private final PointTransactionRepository pointTransactionRepository;
    private final ChapterUnlockRepository chapterUnlockRepository;
    private final TopupPackageProperties topupPackageProperties;
    private final ObjectProvider<PaymentGateway> paymentGatewayProvider;

    public WalletService(UserRepository userRepository,
                         ChapterRepository chapterRepository,
                         TopupOrderRepository topupOrderRepository,
                         PointTransactionRepository pointTransactionRepository,
                         ChapterUnlockRepository chapterUnlockRepository,
                         TopupPackageProperties topupPackageProperties,
                         ObjectProvider<PaymentGateway> paymentGatewayProvider) {
        this.userRepository = userRepository;
        this.chapterRepository = chapterRepository;
        this.topupOrderRepository = topupOrderRepository;
        this.pointTransactionRepository = pointTransactionRepository;
        this.chapterUnlockRepository = chapterUnlockRepository;
        this.topupPackageProperties = topupPackageProperties;
        this.paymentGatewayProvider = paymentGatewayProvider;
    }

    @Transactional(readOnly = true)
    public int getBalance(Integer userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy tài khoản người dùng."));
        return user.getPoints() != null ? user.getPoints() : 0;
    }

    public List<TopupPackageDto> getTopupPackages() {
        return topupPackageProperties.getPackages().stream()
                .map(pkg -> {
                    int basePoints = pkg.getAmountVnd() / 1000;
                    int bonusPercent = basePoints > 0 && pkg.getPoints() > basePoints
                            ? Math.round((pkg.getPoints() - basePoints) * 100f / basePoints)
                            : 0;
                    return TopupPackageDto.builder()
                            .id(pkg.getId())
                            .name(pkg.getName())
                            .amountVnd(pkg.getAmountVnd())
                            .points(pkg.getPoints())
                            .bonusPercent(bonusPercent)
                            .build();
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public List<PointTransactionResponse> getTransactions(Integer userId) {
        return pointTransactionRepository.findByUser_IdOrderByCreatedAtDesc(userId).stream()
                .map(tx -> PointTransactionResponse.builder()
                        .id(tx.getId())
                        .type(tx.getType().name())
                        .amount(tx.getAmount())
                        .ref(tx.getRef())
                        .note(tx.getNote())
                        .createdAt(tx.getCreatedAt())
                        .build())
                .toList();
    }

    @Transactional
    public CreateTopupOrderResponse createTopupOrder(Integer userId, String packageId) {
        if (packageId == null || packageId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Vui lòng chọn gói nạp hợp lệ.");
        }

        TopupPackageConfig pkg = topupPackageProperties.findById(packageId.trim())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Gói nạp không tồn tại."));

        PaymentGateway gateway = paymentGatewayProvider.getIfAvailable();
        if (gateway == null) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Cổng thanh toán hiện chưa sẵn sàng.");
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy tài khoản người dùng."));

        TopupOrder order = new TopupOrder();
        order.setUser(user);
        order.setAmountVnd(pkg.getAmountVnd());
        order.setPoints(pkg.getPoints());
        order.setStatus(TopupOrderStatus.PENDING);
        order.setCreatedAt(LocalDateTime.now());

        TopupOrder saved = topupOrderRepository.save(order);
        PaymentInitResult initResult = gateway.createPayment(saved);

        return CreateTopupOrderResponse.builder()
                .orderId(saved.getId())
                .packageId(pkg.getId())
                .amountVnd(saved.getAmountVnd())
                .points(saved.getPoints())
                .status(saved.getStatus().name())
                .provider(initResult.getProvider())
                .paymentUrl(initResult.getPaymentUrl())
                .build();
    }

    /**
     * Xác nhận đơn nạp thành công (idempotent + atomic).
     * Khi expectedUserId khác null, chỉ cho phép chủ đơn xác nhận (dùng cho mock callback).
     */
    @Transactional
    public TopupConfirmResponse confirmTopupOrder(Integer orderId, Integer expectedUserId) {
        if (orderId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Thiếu mã đơn nạp.");
        }

        TopupOrder order = topupOrderRepository.findById(orderId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy đơn nạp."));

        Integer ownerId = order.getUser().getId();
        if (expectedUserId != null && !expectedUserId.equals(ownerId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bạn không có quyền xác nhận đơn nạp này.");
        }

        LocalDateTime now = LocalDateTime.now();
        int updatedOrders = topupOrderRepository.markAsPaid(
                orderId,
                TopupOrderStatus.PENDING,
                TopupOrderStatus.PAID,
                now
        );

        if (updatedOrders == 0) {
            if (order.getStatus() == TopupOrderStatus.PAID) {
                return TopupConfirmResponse.builder()
                        .orderId(order.getId())
                        .status(TopupOrderStatus.PAID.name())
                        .pointsCredited(0)
                        .points(getBalance(ownerId))
                        .alreadyProcessed(true)
                        .paidAt(order.getPaidAt())
                        .message("Đơn nạp đã được xác nhận trước đó.")
                        .build();
            }
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Đơn nạp không ở trạng thái chờ thanh toán.");
        }

        String ref = "TOPUP-" + orderId;
        if (pointTransactionRepository.existsByRef(ref)) {
            return TopupConfirmResponse.builder()
                    .orderId(order.getId())
                    .status(TopupOrderStatus.PAID.name())
                    .pointsCredited(0)
                    .points(getBalance(ownerId))
                    .alreadyProcessed(true)
                    .paidAt(now)
                    .message("Đơn nạp đã được cộng point trước đó.")
                    .build();
        }

        int credited = userRepository.addPoints(ownerId, order.getPoints());
        if (credited == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy tài khoản nhận point.");
        }

        PointTransaction tx = new PointTransaction();
        tx.setUser(order.getUser());
        tx.setType(PointTransactionType.TOPUP);
        tx.setAmount(order.getPoints());
        tx.setRef(ref);
        tx.setNote("Nạp " + order.getPoints() + " point (đơn #" + orderId + ")");
        tx.setCreatedAt(now);
        pointTransactionRepository.save(tx);

        int newBalance = getBalance(ownerId);
        return TopupConfirmResponse.builder()
                .orderId(order.getId())
                .status(TopupOrderStatus.PAID.name())
                .pointsCredited(order.getPoints())
                .points(newBalance)
                .alreadyProcessed(false)
                .paidAt(now)
                .message("Nạp thành công " + order.getPoints() + " point!")
                .build();
    }

    @Transactional
    public ChapterUnlockResponse unlockChapter(Integer userId, Integer chapterId, boolean isAdmin) {
        Chapter chapter = chapterRepository.findById(chapterId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy chương truyện."));

        // Không cho mua chương của truyện đang bị ẩn
        if (!isAdmin && chapter.getStory() != null && chapter.getStory().isHidden()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy chương truyện.");
        }

        int price = chapter.getPrice() != null ? chapter.getPrice() : 0;
        if (isAdmin || price <= 0) {
            return ChapterUnlockResponse.builder()
                    .chapterId(chapterId)
                    .unlocked(true)
                    .alreadyUnlocked(true)
                    .pointsSpent(0)
                    .remainingPoints(getBalance(userId))
                    .message("Chương này không cần mở khóa.")
                    .build();
        }

        if (chapterUnlockRepository.existsByUser_IdAndChapter_Id(userId, chapterId)) {
            return ChapterUnlockResponse.builder()
                    .chapterId(chapterId)
                    .unlocked(true)
                    .alreadyUnlocked(true)
                    .pointsSpent(0)
                    .remainingPoints(getBalance(userId))
                    .message("Bạn đã mở khóa chương này trước đó.")
                    .build();
        }

        int updated = userRepository.deductPoints(userId, price);
        if (updated == 0) {
            int currentBalance = getBalance(userId);
            String storyTitle = chapter.getStory() != null ? chapter.getStory().getTitle() : null;
            Integer storyId = chapter.getStory() != null ? chapter.getStory().getId() : null;
            throw new PaymentRequiredException(
                    "Số dư không đủ. Bạn cần " + price + " point để mở khóa chương này.",
                    chapterId,
                    price,
                    currentBalance,
                    storyId,
                    storyTitle,
                    chapter.getChapterNumber(),
                    chapter.getTitle()
            );
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy tài khoản người dùng."));

        LocalDateTime now = LocalDateTime.now();
        ChapterUnlock unlock = new ChapterUnlock();
        unlock.setUser(user);
        unlock.setChapter(chapter);
        unlock.setCreatedAt(now);

        try {
            chapterUnlockRepository.saveAndFlush(unlock);
        } catch (DataIntegrityViolationException ex) {
            // Race condition: request song song khác đã mở khóa trước -> rollback trừ point và báo đã mở khóa.
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Chương đang được mở khóa bởi yêu cầu khác, vui lòng tải lại trang.");
        }

        String storyTitle = chapter.getStory() != null ? chapter.getStory().getTitle() : "";
        PointTransaction tx = new PointTransaction();
        tx.setUser(user);
        tx.setType(PointTransactionType.SPEND);
        tx.setAmount(-price);
        tx.setRef("UNLOCK-" + userId + "-" + chapterId);
        tx.setNote("Mở khóa Chương " + chapter.getChapterNumber() + (storyTitle.isEmpty() ? "" : " - " + storyTitle));
        tx.setCreatedAt(now);
        pointTransactionRepository.save(tx);

        int remaining = getBalance(userId);
        return ChapterUnlockResponse.builder()
                .chapterId(chapterId)
                .unlocked(true)
                .alreadyUnlocked(false)
                .pointsSpent(price)
                .remainingPoints(remaining)
                .message("Mở khóa chương thành công!")
                .build();
    }

    @Transactional
    public AdminAdjustPointsResponse adjustPointsByAdmin(Integer targetUserId, Integer amount, String note) {
        if (amount == null || amount == 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Số point điều chỉnh phải khác 0.");
        }

        User target = userRepository.findById(targetUserId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy tài khoản người dùng."));

        PointTransactionType type;
        if (amount > 0) {
            userRepository.addPoints(targetUserId, amount);
            type = PointTransactionType.TOPUP;
        } else {
            int deduct = -amount;
            int updated = userRepository.deductPoints(targetUserId, deduct);
            if (updated == 0) {
                int currentPoints = getBalance(targetUserId);
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Số dư hiện tại (" + currentPoints + " point) không đủ để trừ " + deduct + " point."
                );
            }
            type = PointTransactionType.SPEND;
        }

        String cleanNote = (note != null && !note.isBlank())
                ? note.trim()
                : (amount > 0 ? "Admin cộng " + amount + " point" : "Admin trừ " + (-amount) + " point");

        PointTransaction tx = new PointTransaction();
        tx.setUser(target);
        tx.setType(type);
        tx.setAmount(amount);
        tx.setRef("ADMIN-" + UUID.randomUUID());
        tx.setNote(cleanNote);
        tx.setCreatedAt(LocalDateTime.now());
        PointTransaction savedTx = pointTransactionRepository.save(tx);

        int updatedPoints = getBalance(targetUserId);
        return AdminAdjustPointsResponse.builder()
                .userId(target.getId())
                .username(target.getUsername())
                .adjustedAmount(amount)
                .points(updatedPoints)
                .transactionId(savedTx.getId())
                .message((amount > 0 ? "Đã cộng " + amount : "Đã trừ " + (-amount)) + " point cho tài khoản " + target.getUsername() + ".")
                .build();
    }
}
