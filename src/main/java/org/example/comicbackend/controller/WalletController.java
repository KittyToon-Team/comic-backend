package org.example.comicbackend.controller;

import org.example.comicbackend.controller.dto.*;
import org.example.comicbackend.security.SecurityUtils;
import org.example.comicbackend.service.WalletService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api")
@CrossOrigin(origins = {"http://localhost:5173", "http://localhost:5174", "http://localhost:5175"})
public class WalletController {

    private final WalletService walletService;

    public WalletController(WalletService walletService) {
        this.walletService = walletService;
    }

    @GetMapping("/wallet")
    public ResponseEntity<WalletResponse> getWallet() {
        Integer userId = requireCurrentUserId();
        return ResponseEntity.ok(new WalletResponse(walletService.getBalance(userId)));
    }

    @GetMapping("/wallet/transactions")
    public ResponseEntity<List<PointTransactionResponse>> getTransactions() {
        Integer userId = requireCurrentUserId();
        return ResponseEntity.ok(walletService.getTransactions(userId));
    }

    @GetMapping("/topup/packages")
    public ResponseEntity<List<TopupPackageDto>> getTopupPackages() {
        return ResponseEntity.ok(walletService.getTopupPackages());
    }

    @PostMapping("/topup/orders")
    public ResponseEntity<CreateTopupOrderResponse> createTopupOrder(@RequestBody CreateTopupOrderRequest request) {
        Integer userId = requireCurrentUserId();
        CreateTopupOrderResponse response = walletService.createTopupOrder(
                userId,
                request != null ? request.getPackageId() : null
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    private Integer requireCurrentUserId() {
        return SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Vui lòng đăng nhập để sử dụng ví point."));
    }
}
