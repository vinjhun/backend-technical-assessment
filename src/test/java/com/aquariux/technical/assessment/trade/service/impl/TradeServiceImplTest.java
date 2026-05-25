package com.aquariux.technical.assessment.trade.service.impl;

import com.aquariux.technical.assessment.trade.dto.request.TradeRequest;
import com.aquariux.technical.assessment.trade.dto.response.TradeResponse;
import com.aquariux.technical.assessment.trade.entity.CryptoPair;
import com.aquariux.technical.assessment.trade.entity.CryptoPrice;
import com.aquariux.technical.assessment.trade.entity.Trade;
import com.aquariux.technical.assessment.trade.entity.UserWallet;
import com.aquariux.technical.assessment.trade.enums.TradeType;
import com.aquariux.technical.assessment.trade.mapper.CryptoPairMapper;
import com.aquariux.technical.assessment.trade.mapper.CryptoPriceMapper;
import com.aquariux.technical.assessment.trade.mapper.TradeMapper;
import com.aquariux.technical.assessment.trade.mapper.UserWalletMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Documents the expected wallet movement and audit behavior for trade execution.
 */
@ExtendWith(MockitoExtension.class)
class TradeServiceImplTest {

    @Mock
    private TradeMapper tradeMapper;

    @Mock
    private CryptoPairMapper cryptoPairMapper;

    @Mock
    private CryptoPriceMapper cryptoPriceMapper;

    @Mock
    private UserWalletMapper userWalletMapper;

    private TradeServiceImpl tradeService;

    private CryptoPair btcUsdt;
    private CryptoPrice btcPrice;

    @BeforeEach
    void setUp() {
        WalletMutationService walletMutationService = new WalletMutationService(userWalletMapper);
        TradeRecordingService tradeRecordingService = new TradeRecordingService(tradeMapper);
        tradeService = new TradeServiceImpl(cryptoPairMapper, cryptoPriceMapper, walletMutationService,
                tradeRecordingService);

        btcUsdt = new CryptoPair();
        btcUsdt.setId(1L);
        btcUsdt.setBaseSymbolId(1L);
        btcUsdt.setQuoteSymbolId(3L);
        btcUsdt.setBaseSymbol("BTC");
        btcUsdt.setQuoteSymbol("USDT");
        btcUsdt.setPairName("BTCUSDT");
        btcUsdt.setActive(true);

        btcPrice = new CryptoPrice();
        btcPrice.setCryptoPairId(1L);
        btcPrice.setBidPrice(new BigDecimal("45000.00000000"));
        btcPrice.setAskPrice(new BigDecimal("45100.00000000"));
    }

    @Test
    void executeTrade_WhenBuying_ShouldDebitQuoteWalletCreditBaseWalletAndRecordTrade() {
        TradeRequest request = tradeRequest(1L, "BTCUSDT", TradeType.BUY, "0.10000000");
        UserWallet usdtWallet = wallet(10L, 1L, 3L, "10000.00000000");

        when(cryptoPairMapper.findActiveByPairName("BTCUSDT")).thenReturn(btcUsdt);
        when(cryptoPriceMapper.findLatestByCryptoPairId(1L)).thenReturn(btcPrice);
        when(userWalletMapper.findByUserIdAndSymbolIdForUpdate(1L, 3L)).thenReturn(usdtWallet);
        when(userWalletMapper.findByUserIdAndSymbolIdForUpdate(1L, 1L)).thenReturn(null);
        doAnswer(invocation -> {
            Trade trade = invocation.getArgument(0);
            trade.setId(99L);
            return null;
        }).when(tradeMapper).insertTrade(any(Trade.class));

        TradeResponse response = tradeService.executeTrade(request);

        ArgumentCaptor<UserWallet> walletCaptor = ArgumentCaptor.forClass(UserWallet.class);
        ArgumentCaptor<Trade> tradeCaptor = ArgumentCaptor.forClass(Trade.class);
        verify(userWalletMapper).updateWallet(usdtWallet);
        verify(userWalletMapper).insertWallet(walletCaptor.capture());
        verify(tradeMapper).insertTrade(tradeCaptor.capture());

        assertThat(usdtWallet.getBalance()).isEqualByComparingTo("5490.00000000");
        assertThat(walletCaptor.getValue().getBalance()).isEqualByComparingTo("0.10000000");
        assertThat(tradeCaptor.getValue().getTradeTime().getNano()).isZero();
        assertThat(response.getTradeId()).isEqualTo(99L);
        assertThat(response.getPairName()).isEqualTo("BTCUSDT");
        assertThat(response.getTradeType()).isEqualTo(TradeType.BUY);
        assertThat(response.getPrice()).isEqualByComparingTo("45100.00000000");
        assertThat(response.getTotalAmount()).isEqualByComparingTo("4510.00000000");
    }

    @Test
    void executeTrade_WhenSelling_ShouldDebitBaseWalletCreditQuoteWalletAndRecordTrade() {
        TradeRequest request = tradeRequest(1L, "BTCUSDT", TradeType.SELL, "0.20000000");
        UserWallet btcWallet = wallet(11L, 1L, 1L, "0.50000000");
        UserWallet usdtWallet = wallet(10L, 1L, 3L, "100.00000000");

        when(cryptoPairMapper.findActiveByPairName("BTCUSDT")).thenReturn(btcUsdt);
        when(cryptoPriceMapper.findLatestByCryptoPairId(1L)).thenReturn(btcPrice);
        when(userWalletMapper.findByUserIdAndSymbolIdForUpdate(1L, 1L)).thenReturn(btcWallet);
        when(userWalletMapper.findByUserIdAndSymbolIdForUpdate(1L, 3L)).thenReturn(usdtWallet);
        doAnswer(invocation -> {
            Trade trade = invocation.getArgument(0);
            trade.setId(100L);
            return null;
        }).when(tradeMapper).insertTrade(any(Trade.class));

        TradeResponse response = tradeService.executeTrade(request);

        verify(userWalletMapper).updateWallet(btcWallet);
        verify(userWalletMapper).updateWallet(usdtWallet);
        verify(tradeMapper).insertTrade(any(Trade.class));

        assertThat(btcWallet.getBalance()).isEqualByComparingTo("0.30000000");
        assertThat(usdtWallet.getBalance()).isEqualByComparingTo("9100.00000000");
        assertThat(response.getTradeId()).isEqualTo(100L);
        assertThat(response.getTradeType()).isEqualTo(TradeType.SELL);
        assertThat(response.getPrice()).isEqualByComparingTo("45000.00000000");
        assertThat(response.getTotalAmount()).isEqualByComparingTo("9000.00000000");
    }

    @Test
    void executeTrade_WhenSellCreditHasExtraPrecision_ShouldRoundCreditDown() {
        TradeRequest request = tradeRequest(1L, "BTCUSDT", TradeType.SELL, "1.00000000");
        UserWallet btcWallet = wallet(11L, 1L, 1L, "2.00000000");
        UserWallet usdtWallet = wallet(10L, 1L, 3L, "100.00000000");
        btcPrice.setBidPrice(new BigDecimal("1.000000059"));

        when(cryptoPairMapper.findActiveByPairName("BTCUSDT")).thenReturn(btcUsdt);
        when(cryptoPriceMapper.findLatestByCryptoPairId(1L)).thenReturn(btcPrice);
        when(userWalletMapper.findByUserIdAndSymbolIdForUpdate(1L, 1L)).thenReturn(btcWallet);
        when(userWalletMapper.findByUserIdAndSymbolIdForUpdate(1L, 3L)).thenReturn(usdtWallet);
        doAnswer(invocation -> {
            Trade trade = invocation.getArgument(0);
            trade.setId(101L);
            return null;
        }).when(tradeMapper).insertTrade(any(Trade.class));

        TradeResponse response = tradeService.executeTrade(request);

        assertThat(usdtWallet.getBalance()).isEqualByComparingTo("101.00000005");
        assertThat(response.getPrice()).isEqualByComparingTo("1.00000005");
        assertThat(response.getTotalAmount()).isEqualByComparingTo("1.00000005");
    }

    @Test
    void executeTrade_WhenBalanceIsInsufficient_ShouldRejectWithoutCreatingTrade() {
        TradeRequest request = tradeRequest(1L, "BTCUSDT", TradeType.BUY, "1.00000000");
        UserWallet usdtWallet = wallet(10L, 1L, 3L, "10000.00000000");

        when(cryptoPairMapper.findActiveByPairName("BTCUSDT")).thenReturn(btcUsdt);
        when(cryptoPriceMapper.findLatestByCryptoPairId(1L)).thenReturn(btcPrice);
        when(userWalletMapper.findByUserIdAndSymbolIdForUpdate(1L, 3L)).thenReturn(usdtWallet);

        assertThatThrownBy(() -> tradeService.executeTrade(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Insufficient USDT balance");

        verify(userWalletMapper, never()).updateWallet(any(UserWallet.class));
        verify(userWalletMapper, never()).insertWallet(any(UserWallet.class));
        verify(tradeMapper, never()).insertTrade(any(Trade.class));
    }

    @Test
    void executeTrade_WhenBaseBalanceIsInsufficient_ShouldUseBaseSymbolInError() {
        TradeRequest request = tradeRequest(1L, "BTCUSDT", TradeType.SELL, "1.00000000");
        UserWallet btcWallet = wallet(11L, 1L, 1L, "0.50000000");

        when(cryptoPairMapper.findActiveByPairName("BTCUSDT")).thenReturn(btcUsdt);
        when(cryptoPriceMapper.findLatestByCryptoPairId(1L)).thenReturn(btcPrice);
        when(userWalletMapper.findByUserIdAndSymbolIdForUpdate(1L, 1L)).thenReturn(btcWallet);

        assertThatThrownBy(() -> tradeService.executeTrade(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Insufficient BTC balance");

        verify(userWalletMapper, never()).updateWallet(any(UserWallet.class));
        verify(userWalletMapper, never()).insertWallet(any(UserWallet.class));
        verify(tradeMapper, never()).insertTrade(any(Trade.class));
    }

    @Test
    void executeTrade_WhenQuantityHasTooManyDecimals_ShouldRejectWithoutLookup() {
        TradeRequest request = tradeRequest(1L, "BTCUSDT", TradeType.BUY, "0.123456789");

        assertThatThrownBy(() -> tradeService.executeTrade(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Quantity supports up to 8 decimal places");

        verify(cryptoPairMapper, never()).findActiveByPairName(any());
        verify(tradeMapper, never()).insertTrade(any(Trade.class));
    }

    private TradeRequest tradeRequest(Long userId, String pairName, TradeType tradeType, String quantity) {
        TradeRequest request = new TradeRequest();
        request.setUserId(userId);
        request.setPairName(pairName);
        request.setTradeType(tradeType);
        request.setQuantity(new BigDecimal(quantity));
        return request;
    }

    private UserWallet wallet(Long id, Long userId, Long symbolId, String balance) {
        UserWallet wallet = new UserWallet();
        wallet.setId(id);
        wallet.setUserId(userId);
        wallet.setSymbolId(symbolId);
        wallet.setBalance(new BigDecimal(balance));
        return wallet;
    }
}
