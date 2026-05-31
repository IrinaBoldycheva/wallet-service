package com.walletservice.controller;

import com.walletservice.dto.WalletOperationRequest;
import com.walletservice.dto.WalletResponse;
import com.walletservice.service.WalletService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class WalletController {

    private final WalletService walletService;

    @PostMapping("/wallet")
    public ResponseEntity<WalletResponse> processWalletOperation(
            @Valid @RequestBody WalletOperationRequest request) {
        log.info("Received {} request for wallet {}",
                request.getOperationType(), request.getWalletId());

        WalletResponse response = walletService.processOperation(request);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/wallets/{walletId}")
    public ResponseEntity<WalletResponse> getWalletBalance(
            @PathVariable UUID walletId) {
        log.info("Received balance request for wallet {}", walletId);

        WalletResponse response = walletService.getBalance(walletId);
        return ResponseEntity.ok(response);
    }
}
