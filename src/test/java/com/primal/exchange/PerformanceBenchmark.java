package com.primal.exchange;

import com.primal.exchange.models.*;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Utility class for running OrderBook performance benchmarks
 * Provides methods to measure throughput, latency, and resource usage
 */
public class PerformanceBenchmark {

    private final OrderBook orderBook;
    private final BenchmarkListener listener;
    private final Random random;

    public PerformanceBenchmark(String symbol) {
        this.orderBook = new OrderBook(symbol);
        this.listener = new BenchmarkListener();
        this.orderBook.addListener(listener);
        this.random = new Random(System.currentTimeMillis());
    }

    /**
     * Benchmark simple order matching throughput
     */
    public BenchmarkResult benchmarkSimpleMatching(int iterations) {
        System.out.printf("\n=== Simple Matching Benchmark (%d iterations) ===%n", iterations);
        
        listener.reset();
        BigDecimal price = new BigDecimal("100.00");
        BigDecimal quantity = new BigDecimal("100");
        
        long startTime = System.nanoTime();
        long startMemory = getUsedMemory();
        
        for (int i = 0; i < iterations; i++) {
            // Create matching pair
            Order sellOrder = createOrder("sell" + i, OrderSide.SELL, OrderType.LIMIT, quantity, price);
            Order buyOrder = createOrder("buy" + i, OrderSide.BUY, OrderType.LIMIT, quantity, price);
            
            orderBook.addOrder(sellOrder);
            orderBook.addOrder(buyOrder);
        }
        
        long endTime = System.nanoTime();
        long endMemory = getUsedMemory();
        
        return createResult("Simple Matching", iterations, startTime, endTime, startMemory, endMemory);
    }

    /**
     * Benchmark market order performance against existing book
     */
    public BenchmarkResult benchmarkMarketOrders(int bookDepth, int marketOrders) {
        System.out.printf("\n=== Market Order Benchmark (depth: %d, orders: %d) ===%n", bookDepth, marketOrders);
        
        // Build order book
        buildOrderBook(bookDepth);
        
        listener.reset();
        BigDecimal quantity = new BigDecimal("100");
        
        long startTime = System.nanoTime();
        long startMemory = getUsedMemory();
        
        for (int i = 0; i < marketOrders; i++) {
            OrderSide side = i % 2 == 0 ? OrderSide.BUY : OrderSide.SELL;
            // Use aggressive pricing to simulate market orders
            BigDecimal aggressivePrice = side == OrderSide.BUY ? 
                new BigDecimal("200.00") : new BigDecimal("50.00");
            Order marketOrder = createOrder("market" + i, side, OrderType.LIMIT, quantity, aggressivePrice);
            orderBook.addOrder(marketOrder);
        }
        
        long endTime = System.nanoTime();
        long endMemory = getUsedMemory();
        
        return createResult("Market Orders", marketOrders, startTime, endTime, startMemory, endMemory);
    }

    /**
     * Benchmark order book with varying spread
     */
    public BenchmarkResult benchmarkWithSpread(int iterations, double spreadPercent) {
        System.out.printf("\n=== Spread Benchmark (%d iterations, %.2f%% spread) ===%n", iterations, spreadPercent);
        
        listener.reset();
        BigDecimal basePrice = new BigDecimal("100.00");
        BigDecimal spread = basePrice.multiply(new BigDecimal(spreadPercent / 100.0));
        BigDecimal quantity = new BigDecimal("100");
        
        long startTime = System.nanoTime();
        long startMemory = getUsedMemory();
        
        for (int i = 0; i < iterations; i++) {
            // Create orders with spread
            BigDecimal sellPrice = basePrice.add(spread.divide(new BigDecimal("2")));
            BigDecimal buyPrice = basePrice.subtract(spread.divide(new BigDecimal("2")));
            
            Order sellOrder = createOrder("sell" + i, OrderSide.SELL, OrderType.LIMIT, quantity, sellPrice);
            Order buyOrder = createOrder("buy" + i, OrderSide.BUY, OrderType.LIMIT, quantity, buyPrice);
            
            orderBook.addOrder(sellOrder);
            orderBook.addOrder(buyOrder);
            
            // Occasionally add crossing orders
            if (i % 10 == 0) {
                Order crossingBuy = createOrder("cross" + i, OrderSide.BUY, OrderType.LIMIT, quantity, sellPrice);
                orderBook.addOrder(crossingBuy);
            }
        }
        
        long endTime = System.nanoTime();
        long endMemory = getUsedMemory();
        
        return createResult("Spread Test", iterations, startTime, endTime, startMemory, endMemory);
    }

    /**
     * Benchmark large order fragmentation
     */
    public BenchmarkResult benchmarkFragmentation(int smallOrderCount, BigDecimal largeOrderSize) {
        System.out.printf("\n=== Fragmentation Benchmark (%d small orders vs %s large order) ===%n", 
                         smallOrderCount, largeOrderSize);
        
        listener.reset();
        BigDecimal price = new BigDecimal("100.00");
        BigDecimal smallSize = largeOrderSize.divide(new BigDecimal(smallOrderCount));
        
        // Add large sell order
        Order largeOrder = createOrder("large", OrderSide.SELL, OrderType.LIMIT, largeOrderSize, price);
        orderBook.addOrder(largeOrder);
        
        long startTime = System.nanoTime();
        long startMemory = getUsedMemory();
        
        // Fragment with many small buy orders
        for (int i = 0; i < smallOrderCount; i++) {
            Order smallOrder = createOrder("small" + i, OrderSide.BUY, OrderType.LIMIT, smallSize, price);
            orderBook.addOrder(smallOrder);
        }
        
        long endTime = System.nanoTime();
        long endMemory = getUsedMemory();
        
        return createResult("Fragmentation", smallOrderCount, startTime, endTime, startMemory, endMemory);
    }

    /**
     * Stress test with random orders
     */
    public BenchmarkResult stressTest(int duration_seconds, int ordersPerSecond) {
        System.out.printf("\n=== Stress Test (%d seconds, %d orders/sec target) ===%n", 
                         duration_seconds, ordersPerSecond);
        
        listener.reset();
        BigDecimal basePrice = new BigDecimal("100.00");
        
        long startTime = System.nanoTime();
        long startMemory = getUsedMemory();
        long endTime = startTime + (duration_seconds * 1_000_000_000L);
        
        int orderCount = 0;
        long nextOrderTime = startTime;
        long orderInterval = 1_000_000_000L / ordersPerSecond; // nanoseconds between orders
        
        while (System.nanoTime() < endTime) {
            if (System.nanoTime() >= nextOrderTime) {
                // Generate random order
                OrderSide side = random.nextBoolean() ? OrderSide.BUY : OrderSide.SELL;
                OrderType type = random.nextDouble() < 0.7 ? OrderType.LIMIT : OrderType.MARKET;
                
                BigDecimal priceOffset = new BigDecimal(random.nextGaussian() * 2.0);
                BigDecimal price = basePrice.add(priceOffset);
                if (type == OrderType.MARKET) {
                    // Use aggressive pricing for market orders
                    price = side == OrderSide.BUY ? basePrice.add(new BigDecimal("10.00")) : 
                                                   basePrice.subtract(new BigDecimal("10.00"));
                    type = OrderType.LIMIT; // Convert to aggressive limit order
                }
                BigDecimal quantity = new BigDecimal(50 + random.nextInt(950));
                
                Order order = createOrder("stress" + orderCount, side, type, quantity, price);
                orderBook.addOrder(order);
                
                orderCount++;
                nextOrderTime += orderInterval;
            }
            
            // Small sleep to prevent busy waiting
            try {
                Thread.sleep(0, 100_000); // 0.1ms
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        
        long actualEndTime = System.nanoTime();
        long actualEndMemory = getUsedMemory();
        
        return createResult("Stress Test", orderCount, startTime, actualEndTime, startMemory, actualEndMemory);
    }

    /**
     * Run comprehensive benchmark suite
     */
    public void runComprehensiveBenchmark() {
        System.out.println("\n" + "=".repeat(60));
        System.out.println("         ORDERBOOK PERFORMANCE BENCHMARK SUITE");
        System.out.println("=".repeat(60));
        
        List<BenchmarkResult> results = new ArrayList<>();
        
        // Test 1: Simple matching
        results.add(benchmarkSimpleMatching(50_000));
        
        // Test 2: Market orders
        results.add(benchmarkMarketOrders(1000, 10_000));
        
        // Test 3: Spread scenarios
        results.add(benchmarkWithSpread(25_000, 0.1)); // Tight spread
        results.add(benchmarkWithSpread(25_000, 1.0));  // Wide spread
        
        // Test 4: Fragmentation
        results.add(benchmarkFragmentation(1000, new BigDecimal("100000")));
        
        // Test 5: Stress test
        results.add(stressTest(10, 5000));
        
        // Summary
        printSummary(results);
    }

    private void buildOrderBook(int depth) {
        BigDecimal basePrice = new BigDecimal("100.00");
        BigDecimal quantity = new BigDecimal("100");
        
        for (int i = 0; i < depth; i++) {
            BigDecimal sellPrice = basePrice.add(new BigDecimal(i * 0.01));
            BigDecimal buyPrice = basePrice.subtract(new BigDecimal(i * 0.01));
            
            Order sellOrder = createOrder("book_sell" + i, OrderSide.SELL, OrderType.LIMIT, quantity, sellPrice);
            Order buyOrder = createOrder("book_buy" + i, OrderSide.BUY, OrderType.LIMIT, quantity, buyPrice);
            
            orderBook.addOrder(sellOrder);
            orderBook.addOrder(buyOrder);
        }
    }

    private Order createOrder(String id, OrderSide side, OrderType type, BigDecimal quantity, BigDecimal price) {
        return new Order(id, orderBook.getSymbol(), side, type, TimeInForce.GTC, quantity, price);
    }

    private BenchmarkResult createResult(String testName, int operations, long startTime, long endTime, 
                                       long startMemory, long endMemory) {
        double durationSeconds = (endTime - startTime) / 1_000_000_000.0;
        double throughput = operations / durationSeconds;
        double avgLatencyMicros = (durationSeconds * 1_000_000) / operations;
        long memoryUsed = endMemory - startMemory;
        
        BenchmarkResult result = new BenchmarkResult(
            testName, operations, durationSeconds, throughput, avgLatencyMicros, memoryUsed,
            listener.getMatchCount(), listener.getOrderAddedCount()
        );
        
        result.print();
        return result;
    }

    private long getUsedMemory() {
        Runtime runtime = Runtime.getRuntime();
        return runtime.totalMemory() - runtime.freeMemory();
    }

    private void printSummary(List<BenchmarkResult> results) {
        System.out.println("\n" + "=".repeat(60));
        System.out.println("                    BENCHMARK SUMMARY");
        System.out.println("=".repeat(60));
        
        System.out.printf("%-20s %12s %12s %12s%n", "Test", "Throughput", "Avg Latency", "Matches");
        System.out.printf("%-20s %12s %12s %12s%n", "", "(ops/sec)", "(μs)", "(count)");
        System.out.println("-".repeat(60));
        
        for (BenchmarkResult result : results) {
            System.out.printf("%-20s %12.0f %12.2f %12d%n", 
                result.testName, result.throughput, result.avgLatencyMicros, result.matchCount);
        }
        
        System.out.println("\nPerformance Analysis:");
        double maxThroughput = results.stream().mapToDouble(r -> r.throughput).max().orElse(0);
        double minLatency = results.stream().mapToDouble(r -> r.avgLatencyMicros).min().orElse(0);
        
        System.out.printf("• Peak throughput: %.0f operations/second%n", maxThroughput);
        System.out.printf("• Best latency: %.2f microseconds%n", minLatency);
        System.out.printf("• Estimated daily capacity: %.0f million operations%n", 
                         maxThroughput * 86400 / 1_000_000);
    }

    /**
     * Benchmark result data class
     */
    public static class BenchmarkResult {
        public final String testName;
        public final int operations;
        public final double durationSeconds;
        public final double throughput;
        public final double avgLatencyMicros;
        public final long memoryUsedBytes;
        public final int matchCount;
        public final int orderCount;

        public BenchmarkResult(String testName, int operations, double durationSeconds, 
                             double throughput, double avgLatencyMicros, long memoryUsedBytes,
                             int matchCount, int orderCount) {
            this.testName = testName;
            this.operations = operations;
            this.durationSeconds = durationSeconds;
            this.throughput = throughput;
            this.avgLatencyMicros = avgLatencyMicros;
            this.memoryUsedBytes = memoryUsedBytes;
            this.matchCount = matchCount;
            this.orderCount = orderCount;
        }

        public void print() {
            System.out.printf("Results: %.0f ops/sec, %.2f μs avg latency, %d matches, %.1f MB memory%n",
                             throughput, avgLatencyMicros, matchCount, memoryUsedBytes / 1_048_576.0);
        }
    }

    /**
     * Listener for collecting benchmark metrics
     */
    private static class BenchmarkListener implements OrderBookListener {
        private AtomicInteger matchCount = new AtomicInteger(0);
        private AtomicInteger orderAddedCount = new AtomicInteger(0);
        
        public void reset() {
            matchCount.set(0);
            orderAddedCount.set(0);
        }
        
        public int getMatchCount() { return matchCount.get(); }
        public int getOrderAddedCount() { return orderAddedCount.get(); }
        
        @Override
        public void onOrderAdded(Order order) {
            orderAddedCount.incrementAndGet();
        }
        
        @Override
        public void onOrderRemoved(Order order, String reason) {}
        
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

    /**
     * Main method for running benchmarks standalone
     */
    public static void main(String[] args) {
        PerformanceBenchmark benchmark = new PerformanceBenchmark("BENCHMARK");
        benchmark.runComprehensiveBenchmark();
    }
}