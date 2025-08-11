package com.primal.exchange.models;

/**
 * Represents the type of a trading order
 */
public enum OrderType {
    MARKET,     // Execute immediately at current market price
    LIMIT,      // Execute only at specified price or better
    STOP,       // Becomes market order when stop price is reached
    STOP_LIMIT, // Becomes limit order when stop price is reached
    IOC,        // Immediate or Cancel
    FOK         // Fill or Kill
}