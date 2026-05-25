package com.aquariux.technical.assessment.trade.service.impl;

import com.aquariux.technical.assessment.trade.dto.request.TradeRequest;
import com.aquariux.technical.assessment.trade.dto.response.TradeResponse;
import com.aquariux.technical.assessment.trade.entity.CryptoPair;
import com.aquariux.technical.assessment.trade.entity.CryptoPrice;
import com.aquariux.technical.assessment.trade.entity.Trade;
import com.aquariux.technical.assessment.trade.enums.TradeType;
import com.aquariux.technical.assessment.trade.helper.TradeExecutionHelper;
import com.aquariux.technical.assessment.trade.mapper.CryptoPairMapper;
import com.aquariux.technical.assessment.trade.mapper.CryptoPriceMapper;
import com.aquariux.technical.assessment.trade.service.TradeServiceInterface;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

/**
 * Coordinates market trade execution from request validation through wallet mutation and audit recording.
 */
@Service
@RequiredArgsConstructor
public class TradeServiceImpl implements TradeServiceInterface {

    private final CryptoPairMapper cryptoPairMapper;
    private final CryptoPriceMapper cryptoPriceMapper;
    private final WalletMutationService walletMutationService;
    private final TradeRecordingService tradeRecordingService;

    @Override
    @Transactional
    public TradeResponse executeTrade(TradeRequest tradeRequest) {
        TradeExecutionHelper.validateRequest(tradeRequest);

        String pairName = TradeExecutionHelper.normalizePairName(tradeRequest.getPairName());
        BigDecimal quantity = TradeExecutionHelper.scale(tradeRequest.getQuantity());
        CryptoPair pair = getTradablePair(pairName);
        CryptoPrice price = getLatestPrice(pair);

        if (tradeRequest.getTradeType() == TradeType.BUY) {
            return executeBuy(tradeRequest.getUserId(), pair, price, quantity);
        }

        return executeSell(tradeRequest.getUserId(), pair, price, quantity);
    }

    private CryptoPair getTradablePair(String pairName) {
        CryptoPair pair = cryptoPairMapper.findActiveByPairName(pairName);
        if (pair == null) {
            throw new IllegalArgumentException("Unsupported trading pair: " + pairName);
        }
        return pair;
    }

    private CryptoPrice getLatestPrice(CryptoPair pair) {
        CryptoPrice price = cryptoPriceMapper.findLatestByCryptoPairId(pair.getId());
        if (price == null) {
            throw new IllegalArgumentException("No price available for trading pair: " + pair.getPairName());
        }
        return price;
    }

    /**
     * BUY executes at the latest ask price because the user is taking liquidity from sellers.
     */
    private TradeResponse executeBuy(Long userId, CryptoPair pair, CryptoPrice price, BigDecimal quantity) {
        BigDecimal executionPrice = TradeExecutionHelper.scaleDebit(price.getAskPrice());
        BigDecimal totalAmount = TradeExecutionHelper.calculateTotal(quantity, executionPrice, TradeType.BUY);

        walletMutationService.debitExistingWallet(userId, pair.getQuoteSymbolId(), totalAmount, pair.getQuoteSymbol());
        walletMutationService.creditWallet(userId, pair.getBaseSymbolId(), quantity);

        Trade trade = tradeRecordingService.recordTrade(userId, pair.getId(), TradeType.BUY, quantity, executionPrice,
                totalAmount);
        return TradeExecutionHelper.mapToResponse(trade, pair.getPairName(), TradeType.BUY);
    }

    /**
     * SELL executes at the latest bid price because the user is taking liquidity from buyers.
     */
    private TradeResponse executeSell(Long userId, CryptoPair pair, CryptoPrice price, BigDecimal quantity) {
        BigDecimal executionPrice = TradeExecutionHelper.scaleCredit(price.getBidPrice());
        BigDecimal totalAmount = TradeExecutionHelper.calculateTotal(quantity, executionPrice, TradeType.SELL);

        walletMutationService.debitExistingWallet(userId, pair.getBaseSymbolId(), quantity, pair.getBaseSymbol());
        walletMutationService.creditWallet(userId, pair.getQuoteSymbolId(), totalAmount);

        Trade trade = tradeRecordingService.recordTrade(userId, pair.getId(), TradeType.SELL, quantity, executionPrice,
                totalAmount);
        return TradeExecutionHelper.mapToResponse(trade, pair.getPairName(), TradeType.SELL);
    }
}
