package com.aquariux.technical.assessment.trade.mapper;

import com.aquariux.technical.assessment.trade.entity.CryptoPair;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface CryptoPairMapper {
    
    @Select("""
            SELECT id FROM crypto_pairs WHERE pair_name = #{pairName}
            """)
    Long findIdByPairName(String pairName);

    /**
     * Used by trade execution to reject inactive or unsupported trading pairs before any wallet movement.
     */
    @Select("""
            SELECT cp.id,
                   cp.base_symbol_id,
                   cp.quote_symbol_id,
                   base.symbol AS base_symbol,
                   quote.symbol AS quote_symbol,
                   cp.pair_name,
                   cp.active
            FROM crypto_pairs cp
            INNER JOIN symbols base ON base.id = cp.base_symbol_id
            INNER JOIN symbols quote ON quote.id = cp.quote_symbol_id
            WHERE cp.pair_name = #{pairName} AND cp.active = TRUE
            """)
    CryptoPair findActiveByPairName(String pairName);
}
