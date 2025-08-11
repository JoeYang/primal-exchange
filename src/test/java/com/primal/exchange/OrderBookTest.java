package com.primal.exchange;

import com.primal.exchange.models.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Test class for OrderBook functionality
 */
public class OrderBookTest {
    
    private OrderBook orderBook;
    private TestOrderBookListener listener;
    
    @BeforeEach
    void setUp() {
        orderBook = new OrderBook("ESZ5");
        listener = new TestOrderBookListener();
        orderBook.addListener(listener);
    }
    
    @Test
    void testAddBuyOrder() {
        Order buyOrder = new Order("client1", "ESZ5", OrderSide.BUY, OrderType.LIMIT, 
                                  TimeInForce.GTC, new BigDecimal("100"), new BigDecimal("4500.50"));
        
        orderBook.addOrder(buyOrder);
        
        assertEquals(OrderStatus.NEW, buyOrder.getStatus());
        assertEquals(1, listener.orderAddedCount.get());
        assertEquals(1, listener.bestBidChangedCount.get());
        assertEquals(new BigDecimal("4500.50"), orderBook.getBestBid());
        assertNull(orderBook.getBestAsk());
    }
    
    @Test
    void testAddSellOrder() {
        Order sellOrder = new Order("client1", "ESZ5", OrderSide.SELL, OrderType.LIMIT, 
                                   TimeInForce.GTC, new BigDecimal("100"), new BigDecimal("4501.00"));
        
        orderBook.addOrder(sellOrder);
        
        assertEquals(OrderStatus.NEW, sellOrder.getStatus());
        assertEquals(1, listener.orderAddedCount.get());
        assertEquals(1, listener.bestAskChangedCount.get());
        assertEquals(new BigDecimal("4501.00"), orderBook.getBestAsk());
        assertNull(orderBook.getBestBid());
    }
    
    @Test
    void testOrderMatching() {
        // Add a sell order first
        Order sellOrder = new Order("seller", "ESZ5", OrderSide.SELL, OrderType.LIMIT, 
                                   TimeInForce.GTC, new BigDecimal("100"), new BigDecimal("4500.50"));
        orderBook.addOrder(sellOrder);
        
        // Add a buy order that matches
        Order buyOrder = new Order("buyer", "ESZ5", OrderSide.BUY, OrderType.LIMIT, 
                                  TimeInForce.GTC, new BigDecimal("50"), new BigDecimal("4500.50"));
        orderBook.addOrder(buyOrder);
        
        // Verify trade occurred
        assertEquals(1, listener.tradeExecutedCount.get());
        assertEquals(OrderStatus.FILLED, buyOrder.getStatus());
        assertEquals(OrderStatus.PARTIALLY_FILLED, sellOrder.getStatus());
        assertEquals(new BigDecimal("50"), sellOrder.getFilledQuantity());
        assertEquals(new BigDecimal("50"), buyOrder.getFilledQuantity());
    }
    
    @Test
    void testFullOrderMatching() {
        // Add a sell order
        Order sellOrder = new Order("seller", "ESZ5", OrderSide.SELL, OrderType.LIMIT, 
                                   TimeInForce.GTC, new BigDecimal("100"), new BigDecimal("4500.50"));
        orderBook.addOrder(sellOrder);
        
        // Add a buy order that fully matches
        Order buyOrder = new Order("buyer", "ESZ5", OrderSide.BUY, OrderType.LIMIT, 
                                  TimeInForce.GTC, new BigDecimal("100"), new BigDecimal("4500.50"));
        orderBook.addOrder(buyOrder);
        
        // Verify both orders are filled
        assertEquals(1, listener.tradeExecutedCount.get());
        assertEquals(OrderStatus.FILLED, buyOrder.getStatus());
        assertEquals(OrderStatus.FILLED, sellOrder.getStatus());
        assertEquals(new BigDecimal("100"), sellOrder.getFilledQuantity());
        assertEquals(new BigDecimal("100"), buyOrder.getFilledQuantity());
        
        // Order book should be empty
        assertNull(orderBook.getBestBid());
        assertNull(orderBook.getBestAsk());
    }
    
    @Test
    void testCancelOrder() {
        Order order = new Order("client1", "ESZ5", OrderSide.BUY, OrderType.LIMIT, 
                               TimeInForce.GTC, new BigDecimal("100"), new BigDecimal("4500.50"));
        orderBook.addOrder(order);
        
        Order cancelledOrder = orderBook.cancelOrder(order.getOrderId());
        
        assertNotNull(cancelledOrder);
        assertEquals(OrderStatus.CANCELLED, order.getStatus());
        assertEquals(1, listener.orderRemovedCount.get());
        assertNull(orderBook.getBestBid());
    }
    
    @Test
    void testCancelNonExistentOrder() {
        Order cancelledOrder = orderBook.cancelOrder("non-existent-id");
        assertNull(cancelledOrder);
    }
    
    @Test
    void testMultiplePriceLevels() {
        // Add multiple buy orders at different prices
        Order buy1 = new Order("buyer1", "ESZ5", OrderSide.BUY, OrderType.LIMIT, 
                              TimeInForce.GTC, new BigDecimal("100"), new BigDecimal("4500.00"));
        Order buy2 = new Order("buyer2", "ESZ5", OrderSide.BUY, OrderType.LIMIT, 
                              TimeInForce.GTC, new BigDecimal("100"), new BigDecimal("4500.50"));
        Order buy3 = new Order("buyer3", "ESZ5", OrderSide.BUY, OrderType.LIMIT, 
                              TimeInForce.GTC, new BigDecimal("100"), new BigDecimal("4499.50"));
        
        orderBook.addOrder(buy1);
        orderBook.addOrder(buy2);
        orderBook.addOrder(buy3);
        
        // Best bid should be the highest price
        assertEquals(new BigDecimal("4500.50"), orderBook.getBestBid());
        
        // Cancel the best bid
        orderBook.cancelOrder(buy2.getOrderId());
        
        // Best bid should now be the second highest
        assertEquals(new BigDecimal("4500.00"), orderBook.getBestBid());
    }
    
    @Test
    void testGetDepth() {
        // Add orders at different price levels
        orderBook.addOrder(new Order("b1", "ESZ5", OrderSide.BUY, OrderType.LIMIT, 
                                    TimeInForce.GTC, new BigDecimal("100"), new BigDecimal("4500.00")));
        orderBook.addOrder(new Order("b2", "ESZ5", OrderSide.BUY, OrderType.LIMIT, 
                                    TimeInForce.GTC, new BigDecimal("200"), new BigDecimal("4500.00")));
        orderBook.addOrder(new Order("b3", "ESZ5", OrderSide.BUY, OrderType.LIMIT, 
                                    TimeInForce.GTC, new BigDecimal("150"), new BigDecimal("4499.50")));
        
        orderBook.addOrder(new Order("s1", "ESZ5", OrderSide.SELL, OrderType.LIMIT, 
                                    TimeInForce.GTC, new BigDecimal("100"), new BigDecimal("4501.00")));
        orderBook.addOrder(new Order("s2", "ESZ5", OrderSide.SELL, OrderType.LIMIT, 
                                    TimeInForce.GTC, new BigDecimal("250"), new BigDecimal("4501.50")));
        
        OrderBook.OrderBookDepth depth = orderBook.getDepth(5);
        List<OrderBookListener.PriceLevel> bidDepth = depth.getBids();
        List<OrderBookListener.PriceLevel> askDepth = depth.getAsks();
        
        assertEquals(2, bidDepth.size());
        assertEquals(2, askDepth.size());
        
        // Check bid depth (highest price first)
        assertEquals(new BigDecimal("4500.00"), bidDepth.get(0).getPrice());
        assertEquals(new BigDecimal("300"), bidDepth.get(0).getQuantity());
        assertEquals(new BigDecimal("4499.50"), bidDepth.get(1).getPrice());
        assertEquals(new BigDecimal("150"), bidDepth.get(1).getQuantity());
        
        // Check ask depth (lowest price first)
        assertEquals(new BigDecimal("4501.00"), askDepth.get(0).getPrice());
        assertEquals(new BigDecimal("100"), askDepth.get(0).getQuantity());
        assertEquals(new BigDecimal("4501.50"), askDepth.get(1).getPrice());
        assertEquals(new BigDecimal("250"), askDepth.get(1).getQuantity());
    }
    
    /**
     * Test implementation of OrderBookListener for verification
     */
    private static class TestOrderBookListener implements OrderBookListener {
        AtomicInteger orderAddedCount = new AtomicInteger(0);
        AtomicInteger orderRemovedCount = new AtomicInteger(0);
        AtomicInteger tradeExecutedCount = new AtomicInteger(0);
        AtomicInteger bestBidChangedCount = new AtomicInteger(0);
        AtomicInteger bestAskChangedCount = new AtomicInteger(0);
        AtomicInteger depthChangedCount = new AtomicInteger(0);
        
        @Override
        public void onOrderAdded(Order order) {
            orderAddedCount.incrementAndGet();
        }
        
        @Override
        public void onOrderRemoved(Order order, String reason) {
            orderRemovedCount.incrementAndGet();
        }
        
        @Override
        public void onOrderMatched(Order buyOrder, Order sellOrder, BigDecimal matchedQuantity, BigDecimal matchedPrice) {
            tradeExecutedCount.incrementAndGet();
        }
        
        @Override
        public void onBestBidChanged(String symbol, BigDecimal newBestBid, BigDecimal quantity) {
            bestBidChangedCount.incrementAndGet();
        }
        
        @Override
        public void onBestAskChanged(String symbol, BigDecimal newBestAsk, BigDecimal quantity) {
            bestAskChangedCount.incrementAndGet();
        }
        
        @Override
        public void onDepthChanged(String symbol, List<PriceLevel> bidDepth, List<PriceLevel> askDepth) {
            depthChangedCount.incrementAndGet();
        }
    }
}