package com.aquariux.technical.assessment.trade.dto.response;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * Standard error body for trade validation failures and other client-side request issues.
 */
@Data
public class ErrorResponse {
    private LocalDateTime timestamp;
    private int status;
    private String error;
    private String message;
}
