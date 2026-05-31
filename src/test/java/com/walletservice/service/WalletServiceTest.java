package com.walletservice.service;

import com.walletservice.dto.WalletOperationRequest;
import com.walletservice.dto.WalletResponse;
import com.walletservice.exception.InsufficientFundsException;
import com.walletservice.exception.WalletNotFoundException;
import com.walletservice.model.Wallet;
import com.walletservice.repository.WalletRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WalletServiceTest {

    @Mock
    private WalletRepository walletRepository;

    @InjectMocks
    private WalletService walletService;

    private UUID testWalletId;
    private Wallet testWallet;

    @BeforeEach
    void setUp() {
        testWalletId = UUID.randomUUID();
        testWallet = new Wallet();
        testWallet.setWalletId(testWalletId);
        testWallet.setBalance(new BigDecimal("1000.00"));
    }

    @Test
    void testDeposit_Success() {
        WalletOperationRequest request = new WalletOperationRequest();
        request.setWalletId(testWalletId);
        request.setOperationType(WalletOperationRequest.OperationType.DEPOSIT);
        request.setAmount(new BigDecimal("500.00"));

        Wallet savedWallet = new Wallet();
        savedWallet.setWalletId(testWalletId);
        savedWallet.setBalance(new BigDecimal("1500.00"));

        when(walletRepository.findByIdForUpdate(testWalletId)).thenReturn(Optional.of(testWallet));
        when(walletRepository.save(any(Wallet.class))).thenReturn(savedWallet);

        WalletResponse response = walletService.processOperation(request);

        assertNotNull(response);
        assertEquals(testWalletId, response.getWalletId());
        assertEquals(0, new BigDecimal("1500.00").compareTo(response.getBalance()));

        verify(walletRepository).findByIdForUpdate(testWalletId);
        verify(walletRepository).save(any(Wallet.class));
    }

    @Test
    void testWithdraw_Success() {
        WalletOperationRequest request = new WalletOperationRequest();
        request.setWalletId(testWalletId);
        request.setOperationType(WalletOperationRequest.OperationType.WITHDRAW);
        request.setAmount(new BigDecimal("300.00"));

        Wallet savedWallet = new Wallet();
        savedWallet.setWalletId(testWalletId);
        savedWallet.setBalance(new BigDecimal("700.00"));

        when(walletRepository.findByIdForUpdate(testWalletId)).thenReturn(Optional.of(testWallet));
        when(walletRepository.save(any(Wallet.class))).thenReturn(savedWallet);

        WalletResponse response = walletService.processOperation(request);

        assertNotNull(response);
        assertEquals(testWalletId, response.getWalletId());
        assertEquals(0, new BigDecimal("700.00").compareTo(response.getBalance()));
    }

    @Test
    void testWithdraw_InsufficientFunds() {
        WalletOperationRequest request = new WalletOperationRequest();
        request.setWalletId(testWalletId);
        request.setOperationType(WalletOperationRequest.OperationType.WITHDRAW);
        request.setAmount(new BigDecimal("1500.00"));

        when(walletRepository.findByIdForUpdate(testWalletId)).thenReturn(Optional.of(testWallet));

        assertThrows(InsufficientFundsException.class, () -> {
            walletService.processOperation(request);
        });

        verify(walletRepository).findByIdForUpdate(testWalletId);
        verify(walletRepository, never()).save(any(Wallet.class));
    }

    @Test
    void testProcessOperation_WalletNotFound() {
        WalletOperationRequest request = new WalletOperationRequest();
        request.setWalletId(testWalletId);
        request.setOperationType(WalletOperationRequest.OperationType.DEPOSIT);
        request.setAmount(new BigDecimal("100.00"));

        when(walletRepository.findByIdForUpdate(testWalletId)).thenReturn(Optional.empty());

        assertThrows(WalletNotFoundException.class, () -> {
            walletService.processOperation(request);
        });

        verify(walletRepository).findByIdForUpdate(testWalletId);
        verify(walletRepository, never()).save(any(Wallet.class));
    }

    @Test
    void testGetBalance_Success() {
        when(walletRepository.findByIdWithoutLock(testWalletId)).thenReturn(Optional.of(testWallet));

        WalletResponse response = walletService.getBalance(testWalletId);

        assertNotNull(response);
        assertEquals(testWalletId, response.getWalletId());
        assertEquals(0, new BigDecimal("1000.00").compareTo(response.getBalance()));

        verify(walletRepository).findByIdWithoutLock(testWalletId);
    }

    @Test
    void testGetBalance_WalletNotFound() {
        when(walletRepository.findByIdWithoutLock(testWalletId)).thenReturn(Optional.empty());

        assertThrows(WalletNotFoundException.class, () -> {
            walletService.getBalance(testWalletId);
        });

        verify(walletRepository).findByIdWithoutLock(testWalletId);
    }

    @Test
    void testDeposit_MultipleOperations() {

        WalletOperationRequest request1 = new WalletOperationRequest();
        request1.setWalletId(testWalletId);
        request1.setOperationType(WalletOperationRequest.OperationType.DEPOSIT);
        request1.setAmount(new BigDecimal("200.00"));

        WalletOperationRequest request2 = new WalletOperationRequest();
        request2.setWalletId(testWalletId);
        request2.setOperationType(WalletOperationRequest.OperationType.WITHDRAW);
        request2.setAmount(new BigDecimal("500.00"));

        Wallet walletAfterDeposit = new Wallet();
        walletAfterDeposit.setWalletId(testWalletId);
        walletAfterDeposit.setBalance(new BigDecimal("1200.00"));

        Wallet walletAfterWithdraw = new Wallet();
        walletAfterWithdraw.setWalletId(testWalletId);
        walletAfterWithdraw.setBalance(new BigDecimal("700.00"));

        when(walletRepository.findByIdForUpdate(testWalletId))
                .thenReturn(Optional.of(testWallet))
                .thenReturn(Optional.of(walletAfterDeposit));
        when(walletRepository.save(any(Wallet.class)))
                .thenReturn(walletAfterDeposit)
                .thenReturn(walletAfterWithdraw);


        WalletResponse response1 = walletService.processOperation(request1);
        WalletResponse response2 = walletService.processOperation(request2);


        assertEquals(0, new BigDecimal("1200.00").compareTo(response1.getBalance()));
        assertEquals(0, new BigDecimal("700.00").compareTo(response2.getBalance()));

        verify(walletRepository, times(2)).findByIdForUpdate(testWalletId);
        verify(walletRepository, times(2)).save(any(Wallet.class));
    }

    @Test
    void testWithdraw_ExactBalance() {
        WalletOperationRequest request = new WalletOperationRequest();
        request.setWalletId(testWalletId);
        request.setOperationType(WalletOperationRequest.OperationType.WITHDRAW);
        request.setAmount(new BigDecimal("1000.00"));

        Wallet savedWallet = new Wallet();
        savedWallet.setWalletId(testWalletId);
        savedWallet.setBalance(BigDecimal.ZERO);

        when(walletRepository.findByIdForUpdate(testWalletId)).thenReturn(Optional.of(testWallet));
        when(walletRepository.save(any(Wallet.class))).thenReturn(savedWallet);


        WalletResponse response = walletService.processOperation(request);


        assertNotNull(response);
        assertEquals(0, BigDecimal.ZERO.compareTo(response.getBalance()));
    }
}
