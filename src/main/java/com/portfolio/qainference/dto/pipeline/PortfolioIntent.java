package com.portfolio.qainference.dto.pipeline;

/**
 * Supported portfolio and wealth-management natural-language query intents.
 * Existing GET_* constants are preserved for backward compatibility.
 */
public enum PortfolioIntent {
    GET_PORTFOLIO_VALUE,
    GET_PORTFOLIO_HOLDINGS,
    GET_PORTFOLIO_PERFORMANCE,
    GET_ASSET_ALLOCATION,
    GET_PORTFOLIO_RISK,
    PORTFOLIO_SUMMARY,
    MUTUAL_FUND_DETAILS,
    TRANSACTION_HISTORY,
    INVESTMENT_RETURNS,
    UNKNOWN
}
