package com.aquariux.technical.assessment.trade.dto.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.aquariux.technical.assessment.trade.enums.TradeType;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Returned after a trade commits successfully.
 * The price and total amount reflect the actual execution values persisted in the trade table.
 */
@Data
public class TradeResponse {
    private Long tradeId;
    private Long userId;
    private String pairName;
    private TradeType tradeType;
    private BigDecimal quantity;
    private BigDecimal price;
    private BigDecimal totalAmount;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime tradeTime;
    private String message;
}
