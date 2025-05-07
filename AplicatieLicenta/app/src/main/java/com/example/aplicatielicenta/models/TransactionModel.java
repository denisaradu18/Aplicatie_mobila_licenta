package com.example.aplicatielicenta.models;

import java.util.List;

public class TransactionModel {
    private String transactionId;
    private String buyerId;
    private String sellerId;
    private String productId;
    private long timestamp;
    private List<String> participants;
    private String status;
    private long lastMessageTimestamp;

    private String initialMessage;
    private String requestedPickupTime;
    private String productTitle;
    private String productImageUrl;
    private String otherUserId;
    private String otherUsername;
    private String lastMessage;
    public TransactionModel() {}

    public TransactionModel(String transactionId, String buyerId, String sellerId, String productId, long timestamp, List<String> participants, String status, long lastMessageTimestamp, String initialMessage, String requestedPickupTime, String productTitle, String productImageUrl, String otherUserId, String otherUsername, String lastMessage) {
        this.transactionId = transactionId;
        this.buyerId = buyerId;
        this.sellerId = sellerId;
        this.productId = productId;
        this.timestamp = timestamp;
        this.participants = participants;
        this.status = status;
        this.lastMessageTimestamp = lastMessageTimestamp;
        this.initialMessage = initialMessage;
        this.requestedPickupTime = requestedPickupTime;
        this.productTitle = productTitle;
        this.productImageUrl = productImageUrl;
        this.otherUserId = otherUserId;
        this.otherUsername = otherUsername;
        this.lastMessage = lastMessage;
    }

    public void setTransactionId(String transactionId) {
        this.transactionId = transactionId;
    }

    public void setBuyerId(String buyerId) {
        this.buyerId = buyerId;
    }

    public void setSellerId(String sellerId) {
        this.sellerId = sellerId;
    }

    public void setProductId(String productId) {
        this.productId = productId;
    }

    public void setTimestamp(long timestamp) {
        this.timestamp = timestamp;
    }

    public String getProductTitle() {
        return productTitle;
    }

    public void setProductTitle(String productTitle) {
        this.productTitle = productTitle;
    }

    public String getProductImageUrl() {
        return productImageUrl;
    }

    public void setProductImageUrl(String productImageUrl) {
        this.productImageUrl = productImageUrl;
    }

    public String getOtherUserId() {
        return otherUserId;
    }

    public void setOtherUserId(String otherUserId) {
        this.otherUserId = otherUserId;
    }

    public String getOtherUsername() {
        return otherUsername;
    }

    public void setOtherUsername(String otherUsername) {
        this.otherUsername = otherUsername;
    }

    public String getLastMessage() {
        return lastMessage;
    }

    public void setLastMessage(String lastMessage) {
        this.lastMessage = lastMessage;
    }

    public TransactionModel(String transactionId, String buyerId, String sellerId, String productId, long timestamp, List<String> participants, String status, long lastMessageTimestamp) {
        this.transactionId = transactionId;
        this.buyerId = buyerId;
        this.sellerId = sellerId;
        this.productId = productId;
        this.timestamp = timestamp;
        this.participants = participants;
        this.status = status;
        this.lastMessageTimestamp = lastMessageTimestamp;
    }

    public long getLastMessageTimestamp() {
        return lastMessageTimestamp;
    }

    public void setLastMessageTimestamp(long lastMessageTimestamp) {
        this.lastMessageTimestamp = lastMessageTimestamp;
    }
    public List<String> getParticipants() {
        return participants;
    }

    public String getInitialMessage() { return initialMessage; }
    public void setInitialMessage(String initialMessage) { this.initialMessage = initialMessage; }

    public String getRequestedPickupTime() { return requestedPickupTime; }
    public void setRequestedPickupTime(String requestedPickupTime) { this.requestedPickupTime = requestedPickupTime; }

    public void setParticipants(List<String> participants) {
        this.participants = participants;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getTransactionId() { return transactionId; }

    public String getBuyerId() { return buyerId; }
    public String getSellerId() { return sellerId; }

    public String getProductId() { return productId; }
    public long getTimestamp() { return timestamp; }
}
