package com.primal.exchange;

import com.primal.exchange.models.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Performance tests for OrderBook matching engine
 * These tests measure throughput, latency, and stress scenarios
 */
public class OrderBookPerformanceTest {

    private OrderBook orderBook;
    private PerformanceListener listener;
    private Random random;

    @BeforeEach
    void setUp() {
        orderBook = new OrderBook("PERF");
        listener = new PerformanceListener();
        orderBook.addListener(listener);
        random = new Random(42); // Fixed seed for reproducible results
    }

    /**
     * Test 1: Maximum throughput with immediate matches
     * Measures how many crosses can be achieved per second
     */
    @Test
    @Timeout(30)
    void testMaximumThroughputImmediateMatches() {
        System.out.println("\n=== Maximum Throughput Test (Immediate Matches) ===");
        
        int iterations = 100_000;
        BigDecimal basePrice = new BigDecimal("100.00");
        BigDecimal quantity = new BigDecimal("100");
        
        long startTime = System.nanoTime();
        
        for (int i = 0; i < iterations; i++) {
            // Add sell order
            Order sellOrder = new Order("seller" + i, "PERF", OrderSide.SELL, 
                                      OrderType.LIMIT, TimeInForce.GTC, quantity, basePrice);
            orderBook.addOrder(sellOrder);
            
            // Add matching buy order immediately
            Order buyOrder = new Order("buyer" + i, "PERF", OrderSide.BUY, 
                                     OrderType.LIMIT, TimeInForce.GTC, quantity, basePrice);
            orderBook.addOrder(buyOrder);
        }
        
        long endTime = System.nanoTime();
        double durationSeconds = (endTime - startTime) / 1_000_000_000.0;
        double crossesPerSecond = iterations / durationSeconds;
        
        System.out.printf("Processed %d crosses in %.3f seconds%n", iterations, durationSeconds);
        System.out.printf("Throughput: %.0f crosses/second%n", crossesPerSecond);
        System.out.printf("Average latency per cross: %.3f microseconds%n", 
                         (durationSeconds * 1_000_000) / iterations);
        
        assertEquals(iterations, listener.matchCount.get());
        assertTrue(crossesPerSecond > 10_000, "Should achieve at least 10K crosses/second");
    }

    /**
     * Test 2: Deep order book performance
     * Tests performance when order book has many price levels
     */
    @Test
    @Timeout(30)
    void testDeepOrderBookPerformance() {
        System.out.println("\n=== Deep Order Book Performance Test ===");
        
        // Build deep order book with 1000 price levels
        int priceLevels = 1000;
        BigDecimal basePrice = new BigDecimal("100.00");
        BigDecimal quantity = new BigDecimal("100");
        
        // Add sell orders at increasing prices
        for (int i = 0; i < priceLevels; i++) {
            BigDecimal price = basePrice.add(new BigDecimal(i * 0.01));
            Order sellOrder = new Order("seller" + i, "PERF", OrderSide.SELL, 
                                      OrderType.LIMIT, TimeInForce.GTC, quantity, price);
            orderBook.addOrder(sellOrder);
        }
        
        // Now test matching performance against deep book
        int matchingOrders = 10_000;
        long startTime = System.nanoTime();
        
        for (int i = 0; i < matchingOrders; i++) {
            // Buy at aggressive price (simulates market order behavior)
            BigDecimal aggressivePrice = new BigDecimal("200.00"); // High price to ensure matching
            Order buyOrder = new Order("buyer" + i, "PERF", OrderSide.BUY, 
                                     OrderType.LIMIT, TimeInForce.GTC, quantity, aggressivePrice);
            orderBook.addOrder(buyOrder);
        }
        
        long endTime = System.nanoTime();
        double durationSeconds = (endTime - startTime) / 1_000_000_000.0;
        double ordersPerSecond = matchingOrders / durationSeconds;
        
        System.out.printf("Deep book: %d price levels%n", priceLevels);
        System.out.printf("Processed %d market orders in %.3f seconds%n", matchingOrders, durationSeconds);
        System.out.printf("Throughput: %.0f orders/second%n", ordersPerSecond);
        
        assertTrue(ordersPerSecond > 5_000, "Should maintain good performance with deep book");
    }

    /**
     * Test 3: Partial fill performance
     * Tests performance when orders are partially filled multiple times
     */
    @Test
    @Timeout(30)
    void testPartialFillPerformance() {
        System.out.println("\n=== Partial Fill Performance Test ===");
        
        BigDecimal price = new BigDecimal("100.00");
        BigDecimal largeQuantity = new BigDecimal("10000");
        BigDecimal smallQuantity = new BigDecimal("10");
        
        // Add one large sell order
        Order largeSellOrder = new Order("largeSeller", "PERF", OrderSide.SELL, 
                                       OrderType.LIMIT, TimeInForce.GTC, largeQuantity, price);
        orderBook.addOrder(largeSellOrder);
        
        // Chip away with many small buy orders (leave some unfilled for partial status)
        int smallOrders = 999; // Will create 999 partial fills, leaving 10 quantity unfilled
        long startTime = System.nanoTime();
        
        for (int i = 0; i < smallOrders; i++) {
            Order smallBuyOrder = new Order("buyer" + i, "PERF", OrderSide.BUY, 
                                          OrderType.LIMIT, TimeInForce.GTC, smallQuantity, price);
            orderBook.addOrder(smallBuyOrder);
        }
        
        long endTime = System.nanoTime();
        double durationSeconds = (endTime - startTime) / 1_000_000_000.0;
        double partialFillsPerSecond = smallOrders / durationSeconds;
        
        System.out.printf("Processed %d partial fills in %.3f seconds%n", smallOrders, durationSeconds);
        System.out.printf("Throughput: %.0f partial fills/second%n", partialFillsPerSecond);
        
        assertEquals(smallOrders, listener.matchCount.get());
        assertEquals(OrderStatus.PARTIALLY_FILLED, largeSellOrder.getStatus());
        assertTrue(partialFillsPerSecond > 5_000, "Should handle partial fills efficiently");
    }

    /**
     * Test 4: Mixed workload performance
     * Realistic scenario with mix of order types and sizes
     */
    @Test
    @Timeout(30)
    void testMixedWorkloadPerformance() {
        System.out.println("\n=== Mixed Workload Performance Test ===");
        
        int totalOrders = 50_000;
        BigDecimal basePrice = new BigDecimal("100.00");
        
        long startTime = System.nanoTime();
        
        for (int i = 0; i < totalOrders; i++) {
            // Random order characteristics
            OrderSide side = random.nextBoolean() ? OrderSide.BUY : OrderSide.SELL;
            OrderType type = random.nextDouble() < 0.8 ? OrderType.LIMIT : OrderType.MARKET;
            
            // Price spread around base price
            BigDecimal priceOffset = new BigDecimal(random.nextGaussian() * 0.5);
            BigDecimal price = basePrice.add(priceOffset);
            if (type == OrderType.MARKET) {
                // Use aggressive pricing for market orders
                price = side == OrderSide.BUY ? basePrice.add(new BigDecimal("10.00")) : 
                                               basePrice.subtract(new BigDecimal("10.00"));
                type = OrderType.LIMIT; // Convert to aggressive limit order
            }
            
            // Random quantity between 10 and 1000
            BigDecimal quantity = new BigDecimal(10 + random.nextInt(990));
            
            Order order = new Order("trader" + i, "PERF", side, type, TimeInForce.GTC, quantity, price);
            orderBook.addOrder(order);
        }
        
        long endTime = System.nanoTime();
        double durationSeconds = (endTime - startTime) / 1_000_000_000.0;
        double ordersPerSecond = totalOrders / durationSeconds;
        
        System.out.printf("Processed %d mixed orders in %.3f seconds%n", totalOrders, durationSeconds);
        System.out.printf("Throughput: %.0f orders/second%n", ordersPerSecond);
        System.out.printf("Matches generated: %d%n", listener.matchCount.get());
        System.out.printf("Match ratio: %.2f%%%n", (listener.matchCount.get() * 100.0) / totalOrders);
        
        assertTrue(ordersPerSecond > 10_000, "Should handle mixed workload efficiently");
    }

    /**
     * Test 5: Concurrent access performance
     * Tests thread safety and performance under concurrent load
     */
    @Test
    @Timeout(60)
    void testConcurrentAccessPerformance() throws InterruptedException {
        System.out.println("\n=== Concurrent Access Performance Test ===");
        
        int threadCount = 4;
        int ordersPerThread = 10_000;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch endLatch = new CountDownLatch(threadCount);
        AtomicLong totalOrders = new AtomicLong(0);
        
        // Create worker threads
        for (int t = 0; t < threadCount; t++) {
            final int threadId = t;
            executor.submit(() -> {
                try {
                    startLatch.await(); // Wait for all threads to be ready
                    
                    BigDecimal basePrice = new BigDecimal("100.00");
                    
                    for (int i = 0; i < ordersPerThread; i++) {
                        OrderSide side = (threadId + i) % 2 == 0 ? OrderSide.BUY : OrderSide.SELL;
                        BigDecimal price = basePrice.add(new BigDecimal(random.nextGaussian() * 0.1));
                        BigDecimal quantity = new BigDecimal(100 + random.nextInt(900));
                        
                        Order order = new Order("t" + threadId + "_" + i, "PERF", side, 
                                              OrderType.LIMIT, TimeInForce.GTC, quantity, price);
                        orderBook.addOrder(order);
                        totalOrders.incrementAndGet();
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    endLatch.countDown();
                }
            });
        }
        
        long startTime = System.nanoTime();
        startLatch.countDown(); // Start all threads
        
        assertTrue(endLatch.await(45, TimeUnit.SECONDS), "All threads should complete within timeout");
        
        long endTime = System.nanoTime();
        double durationSeconds = (endTime - startTime) / 1_000_000_000.0;
        double ordersPerSecond = totalOrders.get() / durationSeconds;
        
        executor.shutdown();
        
        System.out.printf("Concurrent test: %d threads, %d orders each%n", threadCount, ordersPerThread);
        System.out.printf("Total orders processed: %d in %.3f seconds%n", totalOrders.get(), durationSeconds);
        System.out.printf("Throughput: %.0f orders/second%n", ordersPerSecond);
        System.out.printf("Matches generated: %d%n", listener.matchCount.get());
        
        assertTrue(ordersPerSecond > 5_000, "Should maintain performance under concurrent load");
    }

    /**
     * Test 6: Memory pressure test
     * Tests performance when order book grows very large
     */
    @Test
    @Timeout(60)
    void testMemoryPressurePerformance() {
        System.out.println("\n=== Memory Pressure Performance Test ===");
        
        // Build very large order book
        int largeOrderCount = 100_000;
        BigDecimal basePrice = new BigDecimal("100.00");
        
        System.out.println("Building large order book...");
        
        // Add many non-matching orders to build up memory pressure
        for (int i = 0; i < largeOrderCount; i++) {
            // Spread orders across wide price range so they don't match
            BigDecimal price = basePrice.add(new BigDecimal(i * 0.01));
            BigDecimal quantity = new BigDecimal(100);
            
            OrderSide side = i % 2 == 0 ? OrderSide.BUY : OrderSide.SELL;
            if (side == OrderSide.BUY) {
                price = basePrice.subtract(new BigDecimal(i * 0.01)); // Lower prices for buys
            }
            
            Order order = new Order("mem" + i, "PERF", side, OrderType.LIMIT, 
                                  TimeInForce.GTC, quantity, price);
            orderBook.addOrder(order);
        }
        
        System.out.printf("Order book built with %d orders%n", largeOrderCount);
        
        // Now test matching performance with large book in memory
        int testMatches = 10_000;
        long startTime = System.nanoTime();
        
        for (int i = 0; i < testMatches; i++) {
            // Create orders that will match at market price
            Order sellOrder = new Order("mseller" + i, "PERF", OrderSide.SELL, 
                                      OrderType.LIMIT, TimeInForce.GTC, 
                                      new BigDecimal("100"), basePrice);
            orderBook.addOrder(sellOrder);
            
            Order buyOrder = new Order("mbuyer" + i, "PERF", OrderSide.BUY, 
                                     OrderType.LIMIT, TimeInForce.GTC, 
                                     new BigDecimal("100"), basePrice);
            orderBook.addOrder(buyOrder);
        }
        
        long endTime = System.nanoTime();
        double durationSeconds = (endTime - startTime) / 1_000_000_000.0;
        double matchesPerSecond = testMatches / durationSeconds;
        
        System.out.printf("With %d orders in memory:%n", largeOrderCount);
        System.out.printf("Processed %d matches in %.3f seconds%n", testMatches, durationSeconds);
        System.out.printf("Throughput: %.0f matches/second%n", matchesPerSecond);
        
        assertTrue(matchesPerSecond > 1_000, "Should maintain reasonable performance under memory pressure");
    }

    /**
     * Performance listener to track metrics
     */
    private static class PerformanceListener implements OrderBookListener {
        AtomicInteger matchCount = new AtomicInteger(0);
        AtomicInteger orderAddedCount = new AtomicInteger(0);
        AtomicInteger orderRemovedCount = new AtomicInteger(0);
        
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
            matchCount.incrementAndGet();
        }
        
        @Override
        public void onBestBidChanged(String symbol, BigDecimal newBestBid, BigDecimal quantity) {}
        
        @Override
        public void onBestAskChanged(String symbol, BigDecimal newBestAsk, BigDecimal quantity) {}
        
        @Override
        public void onDepthChanged(String symbol, List<OrderBookListener.PriceLevel> bidDepth, List<OrderBookListener.PriceLevel> askDepth) {}
    }
}