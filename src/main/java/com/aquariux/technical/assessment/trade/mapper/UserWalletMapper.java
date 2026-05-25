package com.aquariux.technical.assessment.trade.mapper;

import com.aquariux.technical.assessment.trade.dto.internal.UserWalletDto;
import com.aquariux.technical.assessment.trade.entity.UserWallet;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface UserWalletMapper {
    
    @Select("""
            SELECT s.symbol, s.name, uw.balance 
            FROM symbols s 
            INNER JOIN user_wallets uw ON s.id = uw.symbol_id AND uw.user_id = #{userId} 
            ORDER BY s.symbol
            """)
    List<UserWalletDto> findByUserId(Long userId);

    /**
     * Locks one wallet row during trade execution so concurrent trades cannot spend the same balance twice.
     */
    @Select("""
            SELECT id, user_id, symbol_id, balance, updated_at
            FROM user_wallets
            WHERE user_id = #{userId} AND symbol_id = #{symbolId}
            FOR UPDATE
            """)
    UserWallet findByUserIdAndSymbolIdForUpdate(@Param("userId") Long userId, @Param("symbolId") Long symbolId);

    /**
     * Creates a wallet when a user first acquires a cryptocurrency.
     */
    @Insert("""
            INSERT INTO user_wallets (user_id, symbol_id, balance, updated_at)
            VALUES (#{userId}, #{symbolId}, #{balance}, CURRENT_TIMESTAMP)
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    void insertWallet(UserWallet userWallet);

    @Update("""
            UPDATE user_wallets
            SET balance = #{balance}, updated_at = CURRENT_TIMESTAMP
            WHERE id = #{id}
            """)
    void updateWallet(UserWallet userWallet);
}
