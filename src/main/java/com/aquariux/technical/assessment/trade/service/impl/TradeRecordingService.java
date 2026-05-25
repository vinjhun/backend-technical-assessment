package com.aquariux.technical.assessment.trade.service.impl;

import com.aquariux.technical.assessment.trade.entity.Trade;
import com.aquariux.technical.assessment.trade.enums.TradeType;
import com.aquariux.technical.assessment.trade.mapper.TradeMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/**
 * Persists the immutable audit record for a completed trade.
 * This stays as an explicit service call instead of an aspect because a trade row is part of the domain transaction:
 * wallet mutations and the trade audit record must succeed or roll back together.
 */
@Component
@RequiredArgsConstructor
class TradeRecordingService {

    private final TradeMapper tradeMapper;

    Trade recordTrade(Long userId, Long pairId, TradeType tradeType, BigDecimal quantity, BigDecimal price,
                      BigDecimal totalAmount) {
        Trade trade = new Trade();
        trade.setUserId(userId);
        trade.setCryptoPairId(pairId);
        trade.setTradeType(tradeType.name());
        trade.setQuantity(quantity);
        trade.setPrice(price);
        trade.setTotalAmount(totalAmount);
        // H2 stores TIMESTAMP values cleanly at second precision, matching the seed data format: 2025-01-11 14:30:00.
        trade.setTradeTime(LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS));

        tradeMapper.insertTrade(trade);
        return trade;
    }
}
