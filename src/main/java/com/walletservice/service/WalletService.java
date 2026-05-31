package com.walletservice.service;

import com.walletservice.dto.WalletOperationRequest;
import com.walletservice.dto.WalletResponse;
import com.walletservice.exception.InsufficientFundsException;
import com.walletservice.exception.WalletNotFoundException;
import com.walletservice.model.Wallet;
import com.walletservice.repository.WalletRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class WalletService {

    private final WalletRepository walletRepository;

    @Transactional(isolation = Isolation.READ_COMMITTED)
    @Retryable(
            retryFor = {org.springframework.dao.OptimisticLockingFailureException.class,
                    org.springframework.orm.ObjectOptimisticLockingFailureException.class},
            maxAttempts = 3,
            backoff = @Backoff(delay = 100, multiplier = 2)
    )
    public WalletResponse processOperation(WalletOperationRequest request) {
        log.debug("Обработка операции {} для кошелька {} на сумму {}",
                request.getOperationType(), request.getWalletId(), request.getAmount());

        Wallet wallet = walletRepository.findByIdForUpdate(request.getWalletId())
                .orElseThrow(() -> new WalletNotFoundException(
                        "Кошелек не найден с ID: " + request.getWalletId()));

        BigDecimal newBalance;
        if (request.getOperationType() == WalletOperationRequest.OperationType.DEPOSIT) {
            newBalance = wallet.getBalance().add(request.getAmount());
        } else {
            if (wallet.getBalance().compareTo(request.getAmount()) < 0) {
                throw new InsufficientFundsException(
                        String.format("Недостаточно средств. Текущий баланс: %s, Запрошено: %s",
                                wallet.getBalance(), request.getAmount()));
            }
            newBalance = wallet.getBalance().subtract(request.getAmount());
        }

        wallet.setBalance(newBalance);
        wallet = walletRepository.save(wallet);

        log.info("Успешная операция {} для кошелька {}. Новый баланс: {}",
                request.getOperationType(), request.getWalletId(), newBalance);

        return new WalletResponse(wallet.getWalletId(), wallet.getBalance());
    }

    @Transactional(readOnly = true)
    public WalletResponse getBalance(UUID walletId) {
        log.debug("Получение баланса для кошелька {}", walletId);

        Wallet wallet = walletRepository.findByIdWithoutLock(walletId)
                .orElseThrow(() -> new WalletNotFoundException(
                        "Кошелек не найден с ID: " + walletId));

        return new WalletResponse(wallet.getWalletId(), wallet.getBalance());
    }
}