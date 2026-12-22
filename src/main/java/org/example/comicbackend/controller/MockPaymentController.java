package org.example.comicbackend.controller;

import org.example.comicbackend.controller.dto.MockConfirmRequest;
import org.example.comicbackend.controller.dto.TopupConfirmResponse;
import org.example.comicbackend.security.SecurityUtils;
import org.example.comicbackend.service.WalletService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/topup/mock")
@ConditionalOnProperty(name = "payment.mock.enabled", havingValue = "true")
@CrossOrigin(origins = {"http://localhost:5173", "http://localhost:5174", "http://localhost:5175"})
public class MockPaymentController {

    private final WalletService walletService;

    public MockPaymentController(WalletService walletService) {
        this.walletService = walletService;
    }

    @PostMapping("/confirm")
    public ResponseEntity<TopupConfirmResponse> confirmMockTopup(@RequestBody MockConfirmRequest request) {
        Integer userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Vui lòng đăng nhập để xác nhận thanh toán."));
        TopupConfirmResponse response = walletService.confirmTopupOrder(
                request != null ? request.getOrderId() : null,
                userId
        );
        return ResponseEntity.ok(response);
    }
}
