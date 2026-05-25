package com.aquariux.technical.assessment.trade.helper;

import com.aquariux.technical.assessment.trade.dto.request.TradeRequest;
import com.aquariux.technical.assessment.trade.dto.response.TradeResponse;
import com.aquariux.technical.assessment.trade.entity.Trade;
import com.aquariux.technical.assessment.trade.enums.TradeType;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;

/**
 * Pure trade helpers for validation, amount arithmetic, and DTO mapping.
 * Database writes stay in services so side effects remain visible at the orchestration layer.
 */
public final class TradeExecutionHelper {

    private static final int MONEY_SCALE = 8;

    private TradeExecutionHelper() {
    }

    public static void validateRequest(TradeRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Trade request is required");
        }
        if (request.getUserId() == null) {
            throw new IllegalArgumentException("User ID is required");
        }
        if (request.getPairName() == null || request.getPairName().isBlank()) {
            throw new IllegalArgumentException("Pair name is required");
        }
        if (request.getTradeType() == null) {
            throw new IllegalArgumentException("Trade type is required");
        }
        if (request.getQuantity() == null || request.getQuantity().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Quantity must be greater than zero");
        }
        if (fractionalDigits(request.getQuantity()) > MONEY_SCALE) {
            throw new IllegalArgumentException("Quantity supports up to 8 decimal places");
        }
    }

    public static String normalizePairName(String pairName) {
        return pairName.trim().toUpperCase(Locale.ROOT);
    }

    public static BigDecimal scale(BigDecimal value) {
        return value.setScale(MONEY_SCALE, RoundingMode.UNNECESSARY);
    }

    public static BigDecimal scaleDebit(BigDecimal value) {
        return value.setScale(MONEY_SCALE, RoundingMode.UP);
    }

    public static BigDecimal scaleCredit(BigDecimal value) {
        return value.setScale(MONEY_SCALE, RoundingMode.DOWN);
    }

    /**
     * Wallet rounding is intentionally asymmetric: debits round up and credits round down so precision loss never
     * creates money or grants a user more crypto than the exact execution amount.
     */
    public static BigDecimal calculateTotal(BigDecimal quantity, BigDecimal price, TradeType tradeType) {
        BigDecimal exactTotal = quantity.multiply(price);
        if (tradeType == TradeType.BUY) {
            return scaleDebit(exactTotal);
        }
        return scaleCredit(exactTotal);
    }

    public static TradeResponse mapToResponse(Trade trade, String pairName, TradeType tradeType) {
        TradeResponse response = new TradeResponse();
        response.setTradeId(trade.getId());
        response.setUserId(trade.getUserId());
        response.setPairName(pairName);
        response.setTradeType(tradeType);
        response.setQuantity(trade.getQuantity());
        response.setPrice(trade.getPrice());
        response.setTotalAmount(trade.getTotalAmount());
        response.setTradeTime(trade.getTradeTime());
        response.setMessage("Trade executed successfully");
        return response;
    }

    private static int fractionalDigits(BigDecimal value) {
        return Math.max(0, value.stripTrailingZeros().scale());
    }
}
