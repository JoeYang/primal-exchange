package com.primal.exchange.models;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Represents a trading order in the exchange system
 */
public class Order {
    
    private String orderId;
    private String symbol;
    private OrderSide side;
    private OrderType orderType;
    private TimeInForce timeInForce;
    private BigDecimal quantity;
    private BigDecimal price;
    private BigDecimal filledQuantity;
    private OrderStatus status;
    private String clientId;
    private long createdAtNanos;
    private long updatedAtNanos;
    private long expiryTimeNanos;
    
    // Default constructor
    public Order() {
        this.orderId = UUID.randomUUID().toString();
        long currentTime = System.nanoTime();
        this.createdAtNanos = currentTime;
        this.updatedAtNanos = currentTime;
        this.status = OrderStatus.PENDING;
        this.filledQuantity = BigDecimal.ZERO;
        this.expiryTimeNanos = 0; // 0 means no expiry
    }
    
    // Constructor with essential fields
    public Order(String symbol, OrderSide side, OrderType orderType, 
                 TimeInForce timeInForce, BigDecimal quantity, BigDecimal price) {
        this();
        this.symbol = symbol;
        this.side = side;
        this.orderType = orderType;
        this.timeInForce = timeInForce;
        this.quantity = quantity;
        this.price = price;
    }
    
    // Constructor with clientId
    public Order(String clientId, String symbol, OrderSide side, OrderType orderType, 
                 TimeInForce timeInForce, BigDecimal quantity, BigDecimal price) {
        this(symbol, side, orderType, timeInForce, quantity, price);
        this.clientId = clientId;
    }
    
    // Getters and Setters
    public String getOrderId() {
        return orderId;
    }
    
    public void setOrderId(String orderId) {
        this.orderId = orderId;
    }
    
    public String getSymbol() {
        return symbol;
    }
    
    public void setSymbol(String symbol) {
        this.symbol = symbol;
    }
    
    public OrderSide getSide() {
        return side;
    }
    
    public void setSide(OrderSide side) {
        this.side = side;
    }
    
    public OrderType getOrderType() {
        return orderType;
    }
    
    public void setOrderType(OrderType orderType) {
        this.orderType = orderType;
    }
    
    public TimeInForce getTimeInForce() {
        return timeInForce;
    }
    
    public void setTimeInForce(TimeInForce timeInForce) {
        this.timeInForce = timeInForce;
    }
    
    public BigDecimal getQuantity() {
        return quantity;
    }
    
    public void setQuantity(BigDecimal quantity) {
        this.quantity = quantity;
    }
    
    public BigDecimal getPrice() {
        return price;
    }
    
    public void setPrice(BigDecimal price) {
        this.price = price;
    }
    
    public BigDecimal getFilledQuantity() {
        return filledQuantity;
    }
    
    public void setFilledQuantity(BigDecimal filledQuantity) {
        this.filledQuantity = filledQuantity;
        this.updatedAtNanos = System.nanoTime();
    }
    
    public OrderStatus getStatus() {
        return status;
    }
    
    public void setStatus(OrderStatus status) {
        this.status = status;
        this.updatedAtNanos = System.nanoTime();
    }
    
    public String getClientId() {
        return clientId;
    }
    
    public void setClientId(String clientId) {
        this.clientId = clientId;
    }
    
    public long getCreatedAtNanos() {
        return createdAtNanos;
    }
    
    public void setCreatedAtNanos(long createdAtNanos) {
        this.createdAtNanos = createdAtNanos;
    }
    
    public long getUpdatedAtNanos() {
        return updatedAtNanos;
    }
    
    public void setUpdatedAtNanos(long updatedAtNanos) {
        this.updatedAtNanos = updatedAtNanos;
    }
    
    public long getExpiryTimeNanos() {
        return expiryTimeNanos;
    }
    
    public void setExpiryTimeNanos(long expiryTimeNanos) {
        this.expiryTimeNanos = expiryTimeNanos;
    }
    
    // Utility methods
    public BigDecimal getRemainingQuantity() {
        return quantity.subtract(filledQuantity);
    }
    
    public boolean isFullyFilled() {
        return filledQuantity.compareTo(quantity) >= 0;
    }
    
    public boolean isPartiallyFilled() {
        return filledQuantity.compareTo(BigDecimal.ZERO) > 0 && !isFullyFilled();
    }
    
    public boolean isExpired() {
        return expiryTimeNanos > 0 && System.nanoTime() > expiryTimeNanos;
    }
    
    @Override
    public String toString() {
        return String.format("Order{id='%s', symbol='%s', side=%s, type=%s, tif=%s, qty=%s, price=%s, status=%s}",
                orderId, symbol, side, orderType, timeInForce, quantity, price, status);
    }
    
    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (obj == null || getClass() != obj.getClass()) return false;
        Order order = (Order) obj;
        return orderId != null ? orderId.equals(order.orderId) : order.orderId == null;
    }
    
    @Override
    public int hashCode() {
        return orderId != null ? orderId.hashCode() : 0;
    }
}