package com.aquariux.technical.assessment.trade.dto.request;

import com.aquariux.technical.assessment.trade.enums.TradeType;
import lombok.Data;

import java.math.BigDecimal;

/**
 * Request payload for a market trade.
 * Quantity is expressed in the base asset of the pair, for example BTC in BTCUSDT.
 */
@Data
public class TradeRequest {
    private Long userId;
    private String pairName;
    private TradeType tradeType;
    private BigDecimal quantity;
}
