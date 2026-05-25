package com.aquariux.technical.assessment.trade.service.impl;

import com.aquariux.technical.assessment.trade.entity.UserWallet;
import com.aquariux.technical.assessment.trade.helper.TradeExecutionHelper;
import com.aquariux.technical.assessment.trade.mapper.UserWalletMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Applies wallet balance mutations for a trade while the caller's transaction is active.
 * Debit operations require an existing funded wallet; credit operations create the wallet on first acquisition.
 */
@Component
@RequiredArgsConstructor
class WalletMutationService {

    private final UserWalletMapper userWalletMapper;

    /**
     * Locks and debits the wallet that funds a trade.
     */
    void debitExistingWallet(Long userId, Long symbolId, BigDecimal amount, String symbolName) {
        UserWallet wallet = getWalletForUpdate(userId, symbolId);
        requireSufficientBalance(wallet, amount, symbolName);

        wallet.setBalance(TradeExecutionHelper.scale(wallet.getBalance().subtract(amount)));
        userWalletMapper.updateWallet(wallet);
    }

    /**
     * Locks and credits the acquired wallet, creating it when the user does not hold that asset yet.
     */
    void creditWallet(Long userId, Long symbolId, BigDecimal amount) {
        UserWallet wallet = getWalletForUpdate(userId, symbolId);
        if (wallet == null) {
            UserWallet newWallet = new UserWallet();
            newWallet.setUserId(userId);
            newWallet.setSymbolId(symbolId);
            newWallet.setBalance(TradeExecutionHelper.scaleCredit(amount));
            userWalletMapper.insertWallet(newWallet);
            return;
        }

        BigDecimal currentBalance = Objects.requireNonNullElse(wallet.getBalance(), BigDecimal.ZERO);
        wallet.setBalance(TradeExecutionHelper.scaleCredit(currentBalance.add(amount)));
        userWalletMapper.updateWallet(wallet);
    }

    private UserWallet getWalletForUpdate(Long userId, Long symbolId) {
        return userWalletMapper.findByUserIdAndSymbolIdForUpdate(userId, symbolId);
    }

    private void requireSufficientBalance(UserWallet wallet, BigDecimal requiredAmount, String symbolName) {
        if (wallet == null || wallet.getBalance() == null || wallet.getBalance().compareTo(requiredAmount) < 0) {
            throw new IllegalArgumentException("Insufficient " + symbolName + " balance");
        }
    }
}
