package com.primal.exchange.models;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.math.BigDecimal;

public class OrderTest {
    
    @Test
    public void testOrderCreation() {
        // Test creating an order with essential fields
        Order order = new Order("ESZ5", OrderSide.BUY, OrderType.LIMIT, 
                               TimeInForce.GTC, new BigDecimal("10"), new BigDecimal("4500.25"));
        
        assertNotNull(order.getOrderId());
        assertEquals("ESZ5", order.getSymbol());
        assertEquals(OrderSide.BUY, order.getSide());
        assertEquals(OrderType.LIMIT, order.getOrderType());
        assertEquals(TimeInForce.GTC, order.getTimeInForce());
        assertEquals(new BigDecimal("10"), order.getQuantity());
        assertEquals(new BigDecimal("4500.25"), order.getPrice());
        assertEquals(OrderStatus.PENDING, order.getStatus());
        assertEquals(BigDecimal.ZERO, order.getFilledQuantity());
        assertTrue(order.getCreatedAtNanos() > 0);
        assertTrue(order.getUpdatedAtNanos() > 0);
    }
    
    @Test
    public void testOrderUtilityMethods() {
        Order order = new Order("ESZ5", OrderSide.SELL, OrderType.MARKET, 
                               TimeInForce.IOC, new BigDecimal("5"), new BigDecimal("4495.50"));
        
        // Test remaining quantity
        assertEquals(new BigDecimal("5"), order.getRemainingQuantity());
        
        // Test partial fill
        order.setFilledQuantity(new BigDecimal("2"));
        assertEquals(new BigDecimal("3"), order.getRemainingQuantity());
        assertTrue(order.isPartiallyFilled());
        assertFalse(order.isFullyFilled());
        
        // Test full fill
        order.setFilledQuantity(new BigDecimal("5"));
        assertEquals(BigDecimal.ZERO, order.getRemainingQuantity());
        assertTrue(order.isFullyFilled());
        assertFalse(order.isPartiallyFilled());
    }
    
    @Test
    public void testOrderExpiry() {
        Order order = new Order();
        
        // Test non-expired order (default expiry is 0)
        assertFalse(order.isExpired());
        
        // Test expired order (set expiry to past time)
        long pastTime = System.nanoTime() - 1_000_000_000L; // 1 second ago
        order.setExpiryTimeNanos(pastTime);
        assertTrue(order.isExpired());
        
        // Test future expiry
        long futureTime = System.nanoTime() + 1_000_000_000L; // 1 second from now
        order.setExpiryTimeNanos(futureTime);
        assertFalse(order.isExpired());
    }
    
    @Test
    public void testOrderEquality() {
        Order order1 = new Order();
        Order order2 = new Order();
        
        // Different orders should not be equal
        assertNotEquals(order1, order2);
        
        // Same order should be equal to itself
        assertEquals(order1, order1);
        
        // Orders with same ID should be equal
        order2.setOrderId(order1.getOrderId());
        assertEquals(order1, order2);
    }
}