package com.aquariux.technical.assessment.trade.entity;

import lombok.Data;
import java.math.BigDecimal;

@Data
public class CryptoPair {
    private Long id;
    private Long baseSymbolId;
    private Long quoteSymbolId;
    private String baseSymbol;
    private String quoteSymbol;
    private String pairName;
    private Boolean active;
}
