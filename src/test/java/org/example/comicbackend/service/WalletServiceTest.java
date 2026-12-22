package org.example.comicbackend.service;

import org.example.comicbackend.config.TopupPackageProperties;
import org.example.comicbackend.controller.dto.ChapterUnlockResponse;
import org.example.comicbackend.controller.dto.CreateTopupOrderResponse;
import org.example.comicbackend.controller.dto.TopupConfirmResponse;
import org.example.comicbackend.entity.*;
import org.example.comicbackend.exception.PaymentRequiredException;
import org.example.comicbackend.payment.PaymentGateway;
import org.example.comicbackend.payment.PaymentInitResult;
import org.example.comicbackend.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WalletServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private ChapterRepository chapterRepository;
    @Mock private TopupOrderRepository topupOrderRepository;
    @Mock private PointTransactionRepository pointTransactionRepository;
    @Mock private ChapterUnlockRepository chapterUnlockRepository;
    @Mock private ObjectProvider<PaymentGateway> paymentGatewayProvider;
    @Mock private PaymentGateway paymentGateway;

    private TopupPackageProperties topupPackageProperties;
    private WalletService walletService;

    private User user;
    private Chapter paidChapter;

    @BeforeEach
    void setUp() {
        topupPackageProperties = new TopupPackageProperties();
        TopupPackageProperties.TopupPackageConfig pkg = new TopupPackageProperties.TopupPackageConfig();
        pkg.setId("pkg_20k");
        pkg.setName("Gói Phổ Thông");
        pkg.setAmountVnd(20000);
        pkg.setPoints(22);
        topupPackageProperties.setPackages(List.of(pkg));

        walletService = new WalletService(
                userRepository,
                chapterRepository,
                topupOrderRepository,
                pointTransactionRepository,
                chapterUnlockRepository,
                topupPackageProperties,
                paymentGatewayProvider
        );

        user = new User();
        user.setId(1);
        user.setUsername("docgia1");
        user.setPoints(50);

        Story story = new Story();
        story.setId(10);
        story.setTitle("Solo Leveling");

        paidChapter = new Chapter();
        paidChapter.setId(100);
        paidChapter.setChapterNumber(BigDecimal.valueOf(5));
        paidChapter.setTitle("Chương trả phí");
        paidChapter.setAccessType(2);
        paidChapter.setPrice(10);
        paidChapter.setStory(story);
    }

    @Test
    void topupConfirm_success_creditsPointsAndRecordsTransaction() {
        TopupOrder order = new TopupOrder();
        order.setId(7);
        order.setUser(user);
        order.setAmountVnd(20000);
        order.setPoints(22);
        order.setStatus(TopupOrderStatus.PENDING);

        when(topupOrderRepository.findById(7)).thenReturn(Optional.of(order));
        when(topupOrderRepository.markAsPaid(eq(7), eq(TopupOrderStatus.PENDING), eq(TopupOrderStatus.PAID), any(LocalDateTime.class)))
                .thenReturn(1);
        when(pointTransactionRepository.existsByRef("TOPUP-7")).thenReturn(false);
        when(userRepository.addPoints(1, 22)).thenReturn(1);

        User updatedUser = new User();
        updatedUser.setId(1);
        updatedUser.setPoints(72);
        when(userRepository.findById(1)).thenReturn(Optional.of(updatedUser));

        TopupConfirmResponse response = walletService.confirmTopupOrder(7, 1);

        assertEquals(7, response.getOrderId());
        assertEquals("PAID", response.getStatus());
        assertEquals(22, response.getPointsCredited());
        assertEquals(72, response.getPoints());
        assertFalse(response.isAlreadyProcessed());

        verify(userRepository, times(1)).addPoints(1, 22);
        ArgumentCaptor<PointTransaction> txCaptor = ArgumentCaptor.forClass(PointTransaction.class);
        verify(pointTransactionRepository, times(1)).save(txCaptor.capture());
        assertEquals(PointTransactionType.TOPUP, txCaptor.getValue().getType());
        assertEquals(22, txCaptor.getValue().getAmount());
        assertEquals("TOPUP-7", txCaptor.getValue().getRef());
    }

    @Test
    void topupConfirm_calledTwice_doesNotDoubleCredit() {
        TopupOrder paidOrder = new TopupOrder();
        paidOrder.setId(7);
        paidOrder.setUser(user);
        paidOrder.setAmountVnd(20000);
        paidOrder.setPoints(22);
        paidOrder.setStatus(TopupOrderStatus.PAID);
        paidOrder.setPaidAt(LocalDateTime.now());

        when(topupOrderRepository.findById(7)).thenReturn(Optional.of(paidOrder));
        when(topupOrderRepository.markAsPaid(eq(7), eq(TopupOrderStatus.PENDING), eq(TopupOrderStatus.PAID), any(LocalDateTime.class)))
                .thenReturn(0);
        when(userRepository.findById(1)).thenReturn(Optional.of(user));

        TopupConfirmResponse response = walletService.confirmTopupOrder(7, 1);

        assertTrue(response.isAlreadyProcessed());
        assertEquals(0, response.getPointsCredited());
        assertEquals(50, response.getPoints());
        verify(userRepository, never()).addPoints(anyInt(), anyInt());
        verify(pointTransactionRepository, never()).save(any());
    }

    @Test
    void topupConfirm_wrongOwner_throwsForbidden() {
        TopupOrder order = new TopupOrder();
        order.setId(7);
        order.setUser(user);
        order.setStatus(TopupOrderStatus.PENDING);

        when(topupOrderRepository.findById(7)).thenReturn(Optional.of(order));

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> walletService.confirmTopupOrder(7, 999)
        );
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        verify(userRepository, never()).addPoints(anyInt(), anyInt());
    }

    @Test
    void createTopupOrder_usesServerConfiguredPackageValues() {
        when(paymentGatewayProvider.getIfAvailable()).thenReturn(paymentGateway);
        when(userRepository.findById(1)).thenReturn(Optional.of(user));
        when(topupOrderRepository.save(any(TopupOrder.class))).thenAnswer(inv -> {
            TopupOrder o = inv.getArgument(0);
            o.setId(15);
            return o;
        });
        when(paymentGateway.createPayment(any(TopupOrder.class)))
                .thenReturn(PaymentInitResult.builder()
                        .provider("MOCK")
                        .paymentUrl("/api/topup/mock/confirm?orderId=15")
                        .build());

        CreateTopupOrderResponse res = walletService.createTopupOrder(1, "pkg_20k");

        assertEquals(15, res.getOrderId());
        assertEquals(20000, res.getAmountVnd());
        assertEquals(22, res.getPoints());
        assertEquals("PENDING", res.getStatus());
        assertEquals("/api/topup/mock/confirm?orderId=15", res.getPaymentUrl());
    }

    @Test
    void unlockChapter_enoughPoints_deductsAtomicallyAndUnlocks() {
        when(chapterRepository.findById(100)).thenReturn(Optional.of(paidChapter));
        when(chapterUnlockRepository.existsByUser_IdAndChapter_Id(1, 100)).thenReturn(false);
        when(userRepository.deductPoints(1, 10)).thenReturn(1);

        User afterDeduct = new User();
        afterDeduct.setId(1);
        afterDeduct.setPoints(40);
        when(userRepository.findById(1)).thenReturn(Optional.of(user), Optional.of(afterDeduct));

        ChapterUnlockResponse response = walletService.unlockChapter(1, 100, false);

        assertTrue(response.isUnlocked());
        assertFalse(response.isAlreadyUnlocked());
        assertEquals(10, response.getPointsSpent());
        assertEquals(40, response.getRemainingPoints());

        verify(userRepository, times(1)).deductPoints(1, 10);
        verify(chapterUnlockRepository, times(1)).saveAndFlush(any(ChapterUnlock.class));
        ArgumentCaptor<PointTransaction> txCaptor = ArgumentCaptor.forClass(PointTransaction.class);
        verify(pointTransactionRepository, times(1)).save(txCaptor.capture());
        assertEquals(PointTransactionType.SPEND, txCaptor.getValue().getType());
        assertEquals(-10, txCaptor.getValue().getAmount());
        assertEquals("UNLOCK-1-100", txCaptor.getValue().getRef());
    }

    @Test
    void unlockChapter_insufficientPoints_throws402PaymentRequired() {
        User poorUser = new User();
        poorUser.setId(1);
        poorUser.setPoints(5);

        when(chapterRepository.findById(100)).thenReturn(Optional.of(paidChapter));
        when(chapterUnlockRepository.existsByUser_IdAndChapter_Id(1, 100)).thenReturn(false);
        when(userRepository.deductPoints(1, 10)).thenReturn(0);
        when(userRepository.findById(1)).thenReturn(Optional.of(poorUser));

        PaymentRequiredException ex = assertThrows(
                PaymentRequiredException.class,
                () -> walletService.unlockChapter(1, 100, false)
        );

        assertEquals(100, ex.getChapterId());
        assertEquals(10, ex.getPrice());
        assertEquals(5, ex.getCurrentPoints());
        verify(chapterUnlockRepository, never()).saveAndFlush(any());
        verify(pointTransactionRepository, never()).save(any());
    }

    @Test
    void unlockChapter_secondTime_doesNotDeductAgain() {
        when(chapterRepository.findById(100)).thenReturn(Optional.of(paidChapter));
        when(chapterUnlockRepository.existsByUser_IdAndChapter_Id(1, 100)).thenReturn(true);
        when(userRepository.findById(1)).thenReturn(Optional.of(user));

        ChapterUnlockResponse response = walletService.unlockChapter(1, 100, false);

        assertTrue(response.isUnlocked());
        assertTrue(response.isAlreadyUnlocked());
        assertEquals(0, response.getPointsSpent());
        assertEquals(50, response.getRemainingPoints());

        verify(userRepository, never()).deductPoints(anyInt(), anyInt());
        verify(chapterUnlockRepository, never()).saveAndFlush(any());
        verify(pointTransactionRepository, never()).save(any());
    }
}
