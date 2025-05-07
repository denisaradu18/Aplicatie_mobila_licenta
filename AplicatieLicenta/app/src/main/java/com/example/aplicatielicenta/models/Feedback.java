package com.example.aplicatielicenta.models;

public class Feedback {
    private String feedbackId;
    private String userId;
    private String transactionId;
    private String productId;
    private String userRole;
    private String comment;
    private float rating;
    private long timestamp;
    private String receiverUserId;

    // Constructor gol necesar pentru Firestore
    public Feedback() {}

    public Feedback(String feedbackId, String userId, String transactionId, String productId,
                    String userRole, String comment, float rating, long timestamp, String receiverUserId) {
        this.feedbackId = feedbackId;
        this.userId = userId;
        this.transactionId = transactionId;
        this.productId = productId;
        this.userRole = userRole;
        this.comment = comment;
        this.rating = rating;
        this.timestamp = timestamp;
        this.receiverUserId = receiverUserId;

    }

    // Getters și Setters
    public String getFeedbackId() {
        return feedbackId;
    }

    public String getReceiverUserId() {
        return receiverUserId;
    }

    public void setReceiverUserId(String receiverUserId) {
        this.receiverUserId = receiverUserId;
    }

    public void setFeedbackId(String feedbackId) {
        this.feedbackId = feedbackId;
    }

    public String getUserId() {
        return userId;
    }

    public String getTransactionId() {
        return transactionId;
    }

    public String getProductId() {
        return productId;
    }

    public String getUserRole() {
        return userRole;
    }

    public String getComment() {
        return comment;
    }

    public float getRating() {
        return rating;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public void setTransactionId(String transactionId) {
        this.transactionId = transactionId;
    }

    public void setProductId(String productId) {
        this.productId = productId;
    }

    public void setUserRole(String userRole) {
        this.userRole = userRole;
    }

    public void setComment(String comment) {
        this.comment = comment;
    }

    public void setRating(float rating) {
        this.rating = rating;
    }

    public void setTimestamp(long timestamp) {
        this.timestamp = timestamp;
    }
}
