package com.primal.exchange.models;

/**
 * Represents the time-in-force instruction for a trading order
 */
public enum TimeInForce {
    GTC,  // Good Till Cancelled - remains active until filled or cancelled
    GTD,  // Good Till Date - remains active until specified date
    IOC,  // Immediate or Cancel - execute immediately, cancel unfilled portion
    FOK,  // Fill or Kill - execute completely immediately or cancel entirely
    DAY   // Day order - expires at end of trading day
}