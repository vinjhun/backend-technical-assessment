# Trade Service Documentation

## Overview

This document describes the trade service flow using the behavior covered by `TradeServiceImplTest` and the SQL declared in the MyBatis mappers. It avoids assuming external exchange behavior, matching engines, fees, or settlement jobs that are not implemented in this application.

`TradeServiceImpl.executeTrade(...)` is annotated with `@Transactional`. In the implemented service flow, wallet debit, wallet credit, and trade audit insert run in one Spring transaction.

## Test-Backed Scope

The following unit tests define the documented trade execution behavior:

| Test | Behavior covered |
|---|---|
| `executeTrade_WhenBuying_ShouldDebitQuoteWalletCreditBaseWalletAndRecordTrade` | BUY uses ask price, debits quote wallet, credits base wallet, inserts trade, returns generated trade ID. |
| `executeTrade_WhenSelling_ShouldDebitBaseWalletCreditQuoteWalletAndRecordTrade` | SELL uses bid price, debits base wallet, credits quote wallet, inserts trade. |
| `executeTrade_WhenSellCreditHasExtraPrecision_ShouldRoundCreditDown` | SELL credit amount and response values are rounded down to 8 decimal places. |
| `executeTrade_WhenBalanceIsInsufficient_ShouldRejectWithoutCreatingTrade` | Insufficient quote balance rejects a BUY without wallet update, wallet insert, or trade insert. |
| `executeTrade_WhenBaseBalanceIsInsufficient_ShouldUseBaseSymbolInError` | Insufficient base balance rejects a SELL with the base symbol in the error and no persistence. |
| `executeTrade_WhenQuantityHasTooManyDecimals_ShouldRejectWithoutLookup` | Quantity with more than 8 decimal places rejects before pair lookup or trade insert. |

## Common Entry Flow

```mermaid
flowchart TD
    U["User"] --> API["Trade API<br/>POST /api/trades/execute"]
    API --> TS["TradeServiceImpl.executeTrade"]
    TS --> V["Validate request<br/>userId, pairName, tradeType, quantity"]
    V --> N["Normalize pair name<br/>Example: btcusdt -> BTCUSDT"]
    N --> CP["CryptoPairMapper.findActiveByPairName"]
    CP --> CPT["crypto_pairs + symbols<br/>SELECT active pair with base and quote symbols"]
    CPT --> P["CryptoPriceMapper.findLatestByCryptoPairId"]
    P --> PT["crypto_prices<br/>SELECT latest price by created_at DESC, id DESC"]
    PT --> T{"Trade type"}
    T -->|"BUY"| B["Continue to BUY transaction"]
    T -->|"SELL"| S["Continue to SELL transaction"]
```

## BUY Transaction

Test coverage: `executeTrade_WhenBuying_ShouldDebitQuoteWalletCreditBaseWalletAndRecordTrade`.

```mermaid
sequenceDiagram
    actor User
    participant API as Trade API
    participant TS as TradeServiceImpl
    participant WMS as WalletMutationService
    participant UWM as UserWalletMapper
    participant TRS as TradeRecordingService
    participant TM as TradeMapper
    database UW as user_wallets
    database T as trades

    User->>API: Submit BUY request
    API->>TS: executeTrade(request)
    TS->>TS: Use latest ask price
    TS->>TS: Calculate totalAmount = quantity * askPrice
    TS->>WMS: debitExistingWallet(userId, quoteSymbolId, totalAmount, quoteSymbol)
    WMS->>UWM: findByUserIdAndSymbolIdForUpdate
    UWM->>UW: SELECT quote wallet FOR UPDATE
    WMS->>UWM: updateWallet
    UWM->>UW: UPDATE quote wallet balance
    TS->>WMS: creditWallet(userId, baseSymbolId, quantity)
    WMS->>UWM: findByUserIdAndSymbolIdForUpdate
    UWM->>UW: SELECT base wallet FOR UPDATE
    alt Base wallet exists
        WMS->>UWM: updateWallet
        UWM->>UW: UPDATE base wallet balance
    else Base wallet missing
        WMS->>UWM: insertWallet
        UWM->>UW: INSERT base wallet
    end
    TS->>TRS: recordTrade(BUY)
    TRS->>TM: insertTrade
    TM->>T: INSERT trade audit row
    TS-->>API: TradeResponse
    API-->>User: Committed BUY result
```

For `BTCUSDT`, BUY means the user buys `BTC` using `USDT`. The tested example buys `0.10000000 BTC` at ask price `45100.00000000`, debits `4510.00000000 USDT`, credits `0.10000000 BTC`, and returns the generated trade ID.

## SELL Transaction

Test coverage: `executeTrade_WhenSelling_ShouldDebitBaseWalletCreditQuoteWalletAndRecordTrade`.

```mermaid
sequenceDiagram
    actor User
    participant API as Trade API
    participant TS as TradeServiceImpl
    participant WMS as WalletMutationService
    participant UWM as UserWalletMapper
    participant TRS as TradeRecordingService
    participant TM as TradeMapper
    database UW as user_wallets
    database T as trades

    User->>API: Submit SELL request
    API->>TS: executeTrade(request)
    TS->>TS: Use latest bid price
    TS->>TS: Calculate totalAmount = quantity * bidPrice
    TS->>WMS: debitExistingWallet(userId, baseSymbolId, quantity, baseSymbol)
    WMS->>UWM: findByUserIdAndSymbolIdForUpdate
    UWM->>UW: SELECT base wallet FOR UPDATE
    WMS->>UWM: updateWallet
    UWM->>UW: UPDATE base wallet balance
    TS->>WMS: creditWallet(userId, quoteSymbolId, totalAmount)
    WMS->>UWM: findByUserIdAndSymbolIdForUpdate
    UWM->>UW: SELECT quote wallet FOR UPDATE
    alt Quote wallet exists
        WMS->>UWM: updateWallet
        UWM->>UW: UPDATE quote wallet balance
    else Quote wallet missing
        WMS->>UWM: insertWallet
        UWM->>UW: INSERT quote wallet
    end
    TS->>TRS: recordTrade(SELL)
    TRS->>TM: insertTrade
    TM->>T: INSERT trade audit row
    TS-->>API: TradeResponse
    API-->>User: Committed SELL result
```

For `BTCUSDT`, SELL means the user sells `BTC` and receives `USDT`. The tested example sells `0.20000000 BTC` at bid price `45000.00000000`, debits `0.20000000 BTC`, credits `9000.00000000 USDT`, and records the trade.

## Rejection Flow

Test coverage: insufficient balance tests and quantity precision test.

```mermaid
flowchart TD
    U["User"] --> API["Trade API"]
    API --> TS["TradeServiceImpl.executeTrade"]
    TS --> Q{"Quantity has more than 8 decimals?"}
    Q -->|"Yes"| R1["Reject before pair lookup<br/>No trade insert"]
    Q -->|"No"| L["Load pair and price"]
    L --> F{"Funding wallet has enough balance?"}
    F -->|"No"| R2["Reject with insufficient symbol balance<br/>No wallet update<br/>No wallet insert<br/>No trade insert"]
    F -->|"Yes"| M["Continue wallet mutation and trade insert"]
```

## Table Calls And Transaction Role

| Step | Mapper/service | Table called | SQL operation | Transaction role |
|---|---|---|---|---|
| Pair lookup | `CryptoPairMapper.findActiveByPairName` | `crypto_pairs`, `symbols` | `SELECT` with joins for active pair, base symbol, quote symbol | Read before wallet movement. |
| Price lookup | `CryptoPriceMapper.findLatestByCryptoPairId` | `crypto_prices` | `SELECT` latest row ordered by `created_at DESC, id DESC` | Chooses implemented execution price source. |
| Debit funding wallet | `UserWalletMapper.findByUserIdAndSymbolIdForUpdate` then `updateWallet` | `user_wallets` | `SELECT ... FOR UPDATE`, then `UPDATE` | Locks and subtracts from quote wallet for BUY or base wallet for SELL. |
| Credit receiving wallet | `UserWalletMapper.findByUserIdAndSymbolIdForUpdate` then `updateWallet` or `insertWallet` | `user_wallets` | `SELECT ... FOR UPDATE`, then `UPDATE` or `INSERT` | Adds acquired asset or quote proceeds; creates wallet if missing. |
| Trade audit | `TradeMapper.insertTrade` | `trades` | `INSERT` | Records the committed trade and populates generated ID for response. |

## Transaction Behavior Proven By Tests

The BUY test proves the implemented order of financial effect: quote wallet debit, base wallet credit, then trade insert. The SELL test proves the inverse wallet movement: base wallet debit, quote wallet credit, then trade insert.

The insufficient balance tests prove rejected trades do not call `updateWallet`, `insertWallet`, or `insertTrade`. The quantity precision test proves an invalid quantity stops before `CryptoPairMapper.findActiveByPairName` and before `TradeMapper.insertTrade`.

## Rounding Policy

The service uses 8 decimal places to match the database `DECIMAL(20,8)` wallet and trade columns.

- Debits round up when precision must be reduced.
- Credits round down when precision must be reduced.
- User-submitted quantities with more than 8 decimal places are rejected.

The rounding behavior is tested for SELL credit precision. The intent is to prevent precision loss from creating money or crediting more than the exact execution amount.

## Error Handling

Validation and trade rejection paths throw `IllegalArgumentException`. `GlobalExceptionHandler` converts these into HTTP 400 responses with a standard error body.

Common implemented rejection cases:

- Missing user ID, pair name, trade type, or quantity
- Quantity less than or equal to zero
- Quantity with more than 8 decimal places
- Unsupported or inactive trading pair
- No latest price for the pair
- Insufficient base or quote wallet balance
