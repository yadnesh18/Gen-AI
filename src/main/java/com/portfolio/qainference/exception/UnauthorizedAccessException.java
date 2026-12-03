package com.portfolio.qainference.exception;

/**
 * Thrown when a user attempts to access portfolio data, transactions, or documents
 * belonging to another owner without sufficient role permissions.
 */
public class UnauthorizedAccessException extends RuntimeException {

    public UnauthorizedAccessException(String message) {
        super(message);
    }
}
