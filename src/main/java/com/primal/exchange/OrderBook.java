package com.primal.exchange;

import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;

import com.primal.exchange.models.Order;
import com.primal.exchange.models.OrderStatus;
import com.primal.exchange.models.Trade;
import com.primal.exchange.models.OrderSide;
import com.primal.exchange.models.OrderType;

/**
 * High-performance order book implementation using TreeMap for price-time priority
 * Supports O(log n) order insertion/removal and efficient matching
 */
public class OrderBook {
    
    private final String symbol;
    
    // TreeMap for O(log n) price level operations
    // Bids: highest price first (descending)
    private final TreeMap<BigDecimal, PriceLevel> bids = new TreeMap<>(Collections.reverseOrder());
    // Asks: lowest price first (ascending)
    private final TreeMap<BigDecimal, PriceLevel> asks = new TreeMap<>();
    
    // Fast order lookup by ID
    private final ConcurrentHashMap<String, Order> orderMap = new ConcurrentHashMap<>();
    
    // Event listeners
    private final List<OrderBookListener> listeners = new CopyOnWriteArrayList<>();
    
    // Read-write lock for thread safety
    private final ReadWriteLock lock = new ReentrantReadWriteLock();
    
    // Statistics
    private volatile long totalVolume = 0;
    private volatile int totalOrders = 0;
    
    public OrderBook(String symbol) {
        this.symbol = symbol;
    }
    
    /**
     * Add an order to the order book and attempt matching
     * @param order The order to add
     * @return List of trades generated from matching
     */
    public List<Trade> addOrder(Order order) {
        lock.writeLock().lock();
        try {
            List<Trade> trades = new ArrayList<>();
            
            // Validate order
            if (order == null || order.getSymbol() == null || !order.getSymbol().equals(symbol)) {
                throw new IllegalArgumentException("Invalid order or symbol mismatch");
            }
            
            // Set order status to new
            order.setStatus(OrderStatus.NEW);
            
            // Attempt matching first
            if (order.getSide() == OrderSide.BUY) {
                trades.addAll(matchBuyOrder(order));
            } else {
                trades.addAll(matchSellOrder(order));
            }
            
            // Add remaining quantity to book if not fully filled
            if (order.getRemainingQuantity().compareTo(BigDecimal.ZERO) > 0) {
                addOrderToBook(order);
                notifyOrderAdded(order);
            }
            
            return trades;
        } finally {
            lock.writeLock().unlock();
        }
    }
    
    /**
     * Cancel an order by ID
     * @param orderId The order ID to cancel
     * @return The cancelled order, or null if not found
     */
    public Order cancelOrder(String orderId) {
        lock.writeLock().lock();
        try {
            Order order = orderMap.remove(orderId);
            if (order != null) {
                removeOrderFromBook(order);
                order.setStatus(OrderStatus.CANCELLED);
                notifyOrderRemoved(order, "CANCELLED");
                updateBestPrices();
            }
            return order;
        } finally {
            lock.writeLock().unlock();
        }
    }
    
    /**
     * Get the best bid price
     */
    public BigDecimal getBestBid() {
        lock.readLock().lock();
        try {
            return bids.isEmpty() ? null : bids.firstKey();
        } finally {
            lock.readLock().unlock();
        }
    }
    
    /**
     * Get the best ask price
     */
    public BigDecimal getBestAsk() {
        lock.readLock().lock();
        try {
            return asks.isEmpty() ? null : asks.firstKey();
        } finally {
            lock.readLock().unlock();
        }
    }
    
    /**
     * Get the spread (ask - bid)
     */
    public BigDecimal getSpread() {
        lock.readLock().lock();
        try {
            BigDecimal bestBid = getBestBid();
            BigDecimal bestAsk = getBestAsk();
            if (bestBid != null && bestAsk != null) {
                return bestAsk.subtract(bestBid);
            }
            return null;
        } finally {
            lock.readLock().unlock();
        }
    }
    
    /**
     * Get order book depth
     * @param levels Number of price levels to return
     */
    public OrderBookDepth getDepth(int levels) {
        lock.readLock().lock();
        try {
            List<OrderBookListener.PriceLevel> bidLevels = new ArrayList<>();
            List<OrderBookListener.PriceLevel> askLevels = new ArrayList<>();
            
            int count = 0;
            for (Map.Entry<BigDecimal, PriceLevel> entry : bids.entrySet()) {
                if (count >= levels) break;
                PriceLevel level = entry.getValue();
                bidLevels.add(new OrderBookListener.PriceLevel(
                    entry.getKey(), level.getTotalQuantity(), level.getOrderCount()));
                count++;
            }
            
            count = 0;
            for (Map.Entry<BigDecimal, PriceLevel> entry : asks.entrySet()) {
                if (count >= levels) break;
                PriceLevel level = entry.getValue();
                askLevels.add(new OrderBookListener.PriceLevel(
                    entry.getKey(), level.getTotalQuantity(), level.getOrderCount()));
                count++;
            }
            
            return new OrderBookDepth(bidLevels, askLevels);
        } finally {
            lock.readLock().unlock();
        }
    }
    
    /**
     * Register an order book listener
     */
    public void addListener(OrderBookListener listener) {
        listeners.add(listener);
    }
    
    /**
     * Remove an order book listener
     */
    public void removeListener(OrderBookListener listener) {
        listeners.remove(listener);
    }
    
    // Private helper methods
    
    private List<Trade> matchBuyOrder(Order buyOrder) {
        List<Trade> trades = new ArrayList<>();
        
        while (buyOrder.getRemainingQuantity().compareTo(BigDecimal.ZERO) > 0 && !asks.isEmpty()) {
            BigDecimal bestAskPrice = asks.firstKey();
            
            // Check if buy order price is high enough to match
            if (buyOrder.getOrderType() == OrderType.MARKET || 
                buyOrder.getPrice().compareTo(bestAskPrice) >= 0) {
                
                PriceLevel askLevel = asks.get(bestAskPrice);
                Order sellOrder = askLevel.getFirstOrder();
                
                // Calculate match quantity
                BigDecimal matchQuantity = buyOrder.getRemainingQuantity()
                    .min(sellOrder.getRemainingQuantity());
                
                // Create trade
                Trade trade = new Trade(buyOrder, sellOrder, matchQuantity, bestAskPrice);
                trades.add(trade);
                
                // Update order quantities
                buyOrder.setFilledQuantity(buyOrder.getFilledQuantity().add(matchQuantity));
                sellOrder.setFilledQuantity(sellOrder.getFilledQuantity().add(matchQuantity));
                
                // Update order statuses
                if (sellOrder.isFullyFilled()) {
                    sellOrder.setStatus(OrderStatus.FILLED);
                    askLevel.removeOrder(sellOrder);
                    orderMap.remove(sellOrder.getOrderId());
                    notifyOrderRemoved(sellOrder, "FILLED");
                } else if (sellOrder.isPartiallyFilled()) {
                    sellOrder.setStatus(OrderStatus.PARTIALLY_FILLED);
                }
                
                if (buyOrder.isFullyFilled()) {
                    buyOrder.setStatus(OrderStatus.FILLED);
                } else if (buyOrder.isPartiallyFilled()) {
                    buyOrder.setStatus(OrderStatus.PARTIALLY_FILLED);
                }
                
                // Remove empty price level
                if (askLevel.isEmpty()) {
                    asks.remove(bestAskPrice);
                }
                
                // Notify listeners
                notifyOrderMatched(buyOrder, sellOrder, matchQuantity, bestAskPrice);
            } else {
                break; // No more matching possible
            }
        }
        
        return trades;
    }
    
    private List<Trade> matchSellOrder(Order sellOrder) {
        List<Trade> trades = new ArrayList<>();
        
        while (sellOrder.getRemainingQuantity().compareTo(BigDecimal.ZERO) > 0 && !bids.isEmpty()) {
            BigDecimal bestBidPrice = bids.firstKey();
            
            // Check if sell order price is low enough to match
            if (sellOrder.getOrderType() == OrderType.MARKET || 
                sellOrder.getPrice().compareTo(bestBidPrice) <= 0) {
                
                PriceLevel bidLevel = bids.get(bestBidPrice);
                Order buyOrder = bidLevel.getFirstOrder();
                
                // Calculate match quantity
                BigDecimal matchQuantity = sellOrder.getRemainingQuantity()
                    .min(buyOrder.getRemainingQuantity());
                
                // Create trade
                Trade trade = new Trade(buyOrder, sellOrder, matchQuantity, bestBidPrice);
                trades.add(trade);
                
                // Update order quantities
                sellOrder.setFilledQuantity(sellOrder.getFilledQuantity().add(matchQuantity));
                buyOrder.setFilledQuantity(buyOrder.getFilledQuantity().add(matchQuantity));
                
                // Update order statuses
                if (buyOrder.isFullyFilled()) {
                    buyOrder.setStatus(OrderStatus.FILLED);
                    bidLevel.removeOrder(buyOrder);
                    orderMap.remove(buyOrder.getOrderId());
                    notifyOrderRemoved(buyOrder, "FILLED");
                }
                
                if (sellOrder.isFullyFilled()) {
                    sellOrder.setStatus(OrderStatus.FILLED);
                } else if (sellOrder.isPartiallyFilled()) {
                    sellOrder.setStatus(OrderStatus.PARTIALLY_FILLED);
                }
                
                // Remove empty price level
                if (bidLevel.isEmpty()) {
                    bids.remove(bestBidPrice);
                }
                
                // Notify listeners
                notifyOrderMatched(buyOrder, sellOrder, matchQuantity, bestBidPrice);
            } else {
                break; // No more matching possible
            }
        }
        
        return trades;
    }
    
    private void addOrderToBook(Order order) {
        TreeMap<BigDecimal, PriceLevel> side = (order.getSide() == OrderSide.BUY) ? bids : asks;
        
        PriceLevel level = side.computeIfAbsent(order.getPrice(), k -> new PriceLevel(order.getPrice()));
        level.addOrder(order);
        orderMap.put(order.getOrderId(), order);
        
        totalOrders++;
        totalVolume += order.getQuantity().longValue();
        
        updateBestPrices();
    }
    
    private void removeOrderFromBook(Order order) {
        TreeMap<BigDecimal, PriceLevel> side = (order.getSide() == OrderSide.BUY) ? bids : asks;
        
        PriceLevel level = side.get(order.getPrice());
        if (level != null) {
            level.removeOrder(order);
            if (level.isEmpty()) {
                side.remove(order.getPrice());
            }
        }
        
        totalOrders--;
        totalVolume -= order.getRemainingQuantity().longValue();
    }
    
    private void updateBestPrices() {
        // Notify listeners of best price changes
        BigDecimal bestBid = getBestBid();
        BigDecimal bestAsk = getBestAsk();
        
        if (bestBid != null) {
            PriceLevel bidLevel = bids.get(bestBid);
            for (OrderBookListener listener : listeners) {
                listener.onBestBidChanged(symbol, bestBid, bidLevel.getTotalQuantity());
            }
        }
        
        if (bestAsk != null) {
            PriceLevel askLevel = asks.get(bestAsk);
            for (OrderBookListener listener : listeners) {
                listener.onBestAskChanged(symbol, bestAsk, askLevel.getTotalQuantity());
            }
        }
    }
    
    // Notification methods
    private void notifyOrderAdded(Order order) {
        for (OrderBookListener listener : listeners) {
            listener.onOrderAdded(order);
        }
    }
    
    private void notifyOrderRemoved(Order order, String reason) {
        for (OrderBookListener listener : listeners) {
            listener.onOrderRemoved(order, reason);
        }
    }
    
    private void notifyOrderMatched(Order buyOrder, Order sellOrder, BigDecimal quantity, BigDecimal price) {
        for (OrderBookListener listener : listeners) {
            listener.onOrderMatched(buyOrder, sellOrder, quantity, price);
        }
    }
    
    // Getters
    public String getSymbol() { return symbol; }
    public long getTotalVolume() { return totalVolume; }
    public int getTotalOrders() { return totalOrders; }
    
    /**
     * Inner class representing a price level in the order book
     */
    private static class PriceLevel {
        private final BigDecimal price;
        private final LinkedList<Order> orders = new LinkedList<>();
        private BigDecimal totalQuantity = BigDecimal.ZERO;
        
        public PriceLevel(BigDecimal price) {
            this.price = price;
        }
        
        public BigDecimal getPrice() {
            return price;
        }

        public void addOrder(Order order) {
            orders.addLast(order); // FIFO for price-time priority
            totalQuantity = totalQuantity.add(order.getRemainingQuantity());
        }
        
        public void removeOrder(Order order) {
            if (orders.remove(order)) {
                totalQuantity = totalQuantity.subtract(order.getRemainingQuantity());
            }
        }
        
        public Order getFirstOrder() {
            return orders.isEmpty() ? null : orders.getFirst();
        }
        
        public boolean isEmpty() {
            return orders.isEmpty();
        }
        
        public BigDecimal getTotalQuantity() {
            return totalQuantity;
        }
        
        public int getOrderCount() {
            return orders.size();
        }
    }
    
    /**
     * Order book depth snapshot
     */
    public static class OrderBookDepth {
        private final List<OrderBookListener.PriceLevel> bids;
        private final List<OrderBookListener.PriceLevel> asks;
        
        public OrderBookDepth(List<OrderBookListener.PriceLevel> bids, List<OrderBookListener.PriceLevel> asks) {
            this.bids = bids;
            this.asks = asks;
        }
        
        public List<OrderBookListener.PriceLevel> getBids() { return bids; }
        public List<OrderBookListener.PriceLevel> getAsks() { return asks; }
    }
}