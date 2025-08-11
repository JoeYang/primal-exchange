package com.primal.exchange.models;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Represents a trade execution between two orders
 */
public class Trade {
    
    private final String tradeId;
    private final Order buyOrder;
    private final Order sellOrder;
    private final BigDecimal quantity;
    private final BigDecimal price;
    private final long executionTimeNanos;
    private final String symbol;
    
    /**
     * Create a new trade
     * @param buyOrder The buy order
     * @param sellOrder The sell order
     * @param quantity The traded quantity
     * @param price The execution price
     */
    public Trade(Order buyOrder, Order sellOrder, BigDecimal quantity, BigDecimal price) {
        this.tradeId = UUID.randomUUID().toString();
        this.buyOrder = buyOrder;
        this.sellOrder = sellOrder;
        this.quantity = quantity;
        this.price = price;
        this.executionTimeNanos = System.nanoTime();
        this.symbol = buyOrder.getSymbol(); // Assuming both orders have same symbol
    }
    
    // Getters
    public String getTradeId() {
        return tradeId;
    }
    
    public Order getBuyOrder() {
        return buyOrder;
    }
    
    public Order getSellOrder() {
        return sellOrder;
    }
    
    public BigDecimal getQuantity() {
        return quantity;
    }
    
    public BigDecimal getPrice() {
        return price;
    }
    
    public long getExecutionTimeNanos() {
        return executionTimeNanos;
    }
    
    public String getSymbol() {
        return symbol;
    }
    
    /**
     * Calculate the total value of the trade
     * @return quantity * price
     */
    public BigDecimal getValue() {
        return quantity.multiply(price);
    }
    
    /**
     * Get the aggressor side (the order that crossed the spread)
     * @return The side that initiated the trade
     */
    public OrderSide getAggressorSide() {
        // The order with later timestamp is typically the aggressor
        return buyOrder.getCreatedAtNanos() > sellOrder.getCreatedAtNanos() ? 
               OrderSide.BUY : OrderSide.SELL;
    }
    
    @Override
    public String toString() {
        return String.format("Trade{id='%s', symbol='%s', qty=%s, price=%s, value=%s, aggressor=%s}",
                tradeId, symbol, quantity, price, getValue(), getAggressorSide());
    }
    
    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (obj == null || getClass() != obj.getClass()) return false;
        Trade trade = (Trade) obj;
        return tradeId != null ? tradeId.equals(trade.tradeId) : trade.tradeId == null;
    }
    
    @Override
    public int hashCode() {
        return tradeId != null ? tradeId.hashCode() : 0;
    }
}