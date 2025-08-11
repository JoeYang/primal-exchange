package com.primal.exchange;

import java.math.BigDecimal;
import java.util.List;

import com.primal.exchange.models.Order;

/**
 * Interface for listening to order book events
 * Implementations can register with OrderBook to receive notifications
 */
public interface OrderBookListener {
    
    /**
     * Called when a new order is added to the order book
     * @param order The order that was added
     */
    void onOrderAdded(Order order);
    
    /**
     * Called when an order is removed from the order book
     * @param order The order that was removed
     * @param reason The reason for removal (FILLED, CANCELLED, EXPIRED, etc.)
     */
    void onOrderRemoved(Order order, String reason);
    
    /**
     * Called when an order is partially or fully matched
     * @param buyOrder The buy order involved in the match
     * @param sellOrder The sell order involved in the match
     * @param matchedQuantity The quantity that was matched
     * @param matchedPrice The price at which the match occurred
     */
    void onOrderMatched(Order buyOrder, Order sellOrder, BigDecimal matchedQuantity, BigDecimal matchedPrice);
    
    /**
     * Called when the best bid price changes
     * @param symbol The symbol
     * @param newBestBid The new best bid price (null if no bids)
     * @param quantity The total quantity at the best bid level
     */
    void onBestBidChanged(String symbol, BigDecimal newBestBid, BigDecimal quantity);
    
    /**
     * Called when the best ask price changes
     * @param symbol The symbol
     * @param newBestAsk The new best ask price (null if no asks)
     * @param quantity The total quantity at the best ask level
     */
    void onBestAskChanged(String symbol, BigDecimal newBestAsk, BigDecimal quantity);
    
    /**
     * Called when the order book depth changes significantly
     * @param symbol The symbol
     * @param bids List of bid levels (price, quantity)
     * @param asks List of ask levels (price, quantity)
     */
    void onDepthChanged(String symbol, List<PriceLevel> bids, List<PriceLevel> asks);
    
    /**
     * Represents a price level in the order book
     */
    class PriceLevel {
        private final BigDecimal price;
        private final BigDecimal quantity;
        private final int orderCount;
        
        public PriceLevel(BigDecimal price, BigDecimal quantity, int orderCount) {
            this.price = price;
            this.quantity = quantity;
            this.orderCount = orderCount;
        }
        
        public BigDecimal getPrice() { return price; }
        public BigDecimal getQuantity() { return quantity; }
        public int getOrderCount() { return orderCount; }
        
        @Override
        public String toString() {
            return String.format("PriceLevel{price=%s, qty=%s, orders=%d}", price, quantity, orderCount);
        }
    }
}