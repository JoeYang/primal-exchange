package com.primal.exchange.models;

/**
 * Represents the current status of a trading order
 */
public enum OrderStatus {
    PENDING,           // Order received but not yet processed
    NEW,               // Order accepted by the exchange
    PARTIALLY_FILLED,  // Order partially executed
    FILLED,            // Order completely executed
    CANCELLED,         // Order cancelled by user or system
    REJECTED,          // Order rejected by the exchange
    EXPIRED            // Order expired due to time constraints
}