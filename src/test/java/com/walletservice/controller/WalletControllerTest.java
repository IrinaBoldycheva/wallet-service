package com.walletservice.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.walletservice.dto.WalletOperationRequest;
import com.walletservice.dto.WalletResponse;
import com.walletservice.model.Wallet;
import com.walletservice.repository.WalletRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;
import org.junit.jupiter.api.Disabled;

import java.math.BigDecimal;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class WalletControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private WalletRepository walletRepository;

    private UUID testWalletId;

    @BeforeEach
    void setUp() {
        testWalletId = UUID.randomUUID();
        Wallet wallet = new Wallet();
        wallet.setWalletId(testWalletId);
        wallet.setBalance(new BigDecimal("1000.00"));
        walletRepository.save(wallet);
    }

    @Test
    void testDeposit() throws Exception {
        WalletOperationRequest request = new WalletOperationRequest();
        request.setWalletId(testWalletId);
        request.setOperationType(WalletOperationRequest.OperationType.DEPOSIT);
        request.setAmount(new BigDecimal("500.00"));

        mockMvc.perform(post("/api/v1/wallet")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.walletId").value(testWalletId.toString()))
                .andExpect(jsonPath("$.balance").value(1500.00));
    }

    @Test
    void testWithdraw() throws Exception {
        WalletOperationRequest request = new WalletOperationRequest();
        request.setWalletId(testWalletId);
        request.setOperationType(WalletOperationRequest.OperationType.WITHDRAW);
        request.setAmount(new BigDecimal("300.00"));

        mockMvc.perform(post("/api/v1/wallet")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(700.00));
    }

    @Test
    void testInsufficientFunds() throws Exception {
        WalletOperationRequest request = new WalletOperationRequest();
        request.setWalletId(testWalletId);
        request.setOperationType(WalletOperationRequest.OperationType.WITHDRAW);
        request.setAmount(new BigDecimal("1500.00"));

        mockMvc.perform(post("/api/v1/wallet")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Недостаточно средств"));
    }

    @Test
    void testWalletNotFound() throws Exception {
        UUID nonExistentId = UUID.randomUUID();
        WalletOperationRequest request = new WalletOperationRequest();
        request.setWalletId(nonExistentId);
        request.setOperationType(WalletOperationRequest.OperationType.DEPOSIT);
        request.setAmount(new BigDecimal("100.00"));

        mockMvc.perform(post("/api/v1/wallet")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound());
    }

    @Test
    void testInvalidJson() throws Exception {
        String invalidJson = "{\"walletId\": \"invalid-uuid\", \"operationType\": \"INVALID\"}";

        mockMvc.perform(post("/api/v1/wallet")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidJson))
                .andExpect(status().isBadRequest());
    }

    @Test
    void testGetBalance() throws Exception {
        mockMvc.perform(get("/api/v1/wallets/{walletId}", testWalletId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.walletId").value(testWalletId.toString()))
                .andExpect(jsonPath("$.balance").value(1000.00));
    }

    @Test
    @Disabled("Requires PostgreSQL with pessimistic locking - run with 'docker-compose up'")
    void testConcurrentOperations() throws Exception {
        int threadCount = 10; // Уменьшаем количество потоков для H2
        BigDecimal depositAmount = new BigDecimal("10.00");
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch latch = new CountDownLatch(threadCount);
        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger errorCount = new AtomicInteger(0);

        for (int i = 0; i < threadCount; i++) {
            executor.submit(() -> {
                try {
                    WalletOperationRequest request = new WalletOperationRequest();
                    request.setWalletId(testWalletId);
                    request.setOperationType(WalletOperationRequest.OperationType.DEPOSIT);
                    request.setAmount(depositAmount);

                    MvcResult result = mockMvc.perform(post("/api/v1/wallet")
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(objectMapper.writeValueAsString(request)))
                            .andReturn();

                    if (result.getResponse().getStatus() == 200) {
                        successCount.incrementAndGet();
                    } else {
                        errorCount.incrementAndGet();
                    }
                } catch (Exception e) {
                    errorCount.incrementAndGet();
                } finally {
                    latch.countDown();
                }
            });
        }

        latch.await();
        executor.shutdown();

        // Проверяем, что большая часть запросов успешна
        assertTrue(successCount.get() >= threadCount * 0.8,
                "At least 80% of requests should succeed. Success: " + successCount.get());

        // Проверяем финальный баланс
        MvcResult result = mockMvc.perform(get("/api/v1/wallets/{walletId}", testWalletId))
                .andReturn();

        WalletResponse response = objectMapper.readValue(
                result.getResponse().getContentAsString(),
                WalletResponse.class);

        BigDecimal expectedMinBalance = new BigDecimal("1000.00")
                .add(depositAmount.multiply(new BigDecimal(successCount.get())));

        // Баланс должен быть не меньше ожидаемого
        assertTrue(response.getBalance().compareTo(expectedMinBalance) >= 0,
                "Balance should be at least " + expectedMinBalance + " but was " + response.getBalance());
    }
}
