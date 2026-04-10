package com.example.aplicatielicenta.notification;

public class NotificationModel {
    private String notificationId;
    private String title;
    private String message;
    private long timestamp;
    private String type;
    private String transactionId;
    private String productId;
    private String userRole;
    private Boolean read;
    private Boolean feedbackProvided;
    private String fromUserId;
    private String status;
    private String pickupTime;
    private String initialMessage;
    private String otherUserName;
    private String otherUserId;
    private String toUserId;
    private String productName;
    private Boolean requestResponded;
    public NotificationModel() {}
    public String getNotificationId() {
        return notificationId;
    }
    public String getStatus() {
        return status;
    }

    public Boolean getRequestResponded() {
        return requestResponded;
    }

    public void setRequestResponded(Boolean requestResponded) {
        this.requestResponded = requestResponded;
    }

    public String getPickupTime() {
        return pickupTime;
    }

    public String getOtherUserName() {
        return otherUserName;
    }

    public void setOtherUserName(String otherUserName) {
        this.otherUserName = otherUserName;
    }

    public String getOtherUserId() {
        return otherUserId;
    }

    public void setOtherUserId(String otherUserId) {
        this.otherUserId = otherUserId;
    }

    public String getToUserId() {
        return toUserId;
    }

    public void setToUserId(String toUserId) {
        this.toUserId = toUserId;
    }

    public String getProductName() {
        return productName;
    }

    public void setProductName(String productName) {
        this.productName = productName;
    }

    public void setPickupTime(String pickupTime) {
        this.pickupTime = pickupTime;
    }

    public void setStatus(String status) {
        this.status = status;
    }
    public void setNotificationId(String notificationId) {
        this.notificationId = notificationId;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(long timestamp) {
        this.timestamp = timestamp;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getTransactionId() {
        return transactionId;
    }

    public void setTransactionId(String transactionId) {
        this.transactionId = transactionId;
    }

    public String getProductId() {
        return productId;
    }

    public void setProductId(String productId) {
        this.productId = productId;
    }

    public String getUserRole() {
        return userRole;
    }

    public void setUserRole(String userRole) {
        this.userRole = userRole;
    }

    public Boolean getRead() {
        return read;
    }

    public void setRead(Boolean read) {
        this.read = read;
    }

    public Boolean getFeedbackProvided() {
        return feedbackProvided;
    }

    public void setFeedbackProvided(Boolean feedbackProvided) {
        this.feedbackProvided = feedbackProvided;
    }

    public String getFromUserId() {
        return fromUserId;
    }

    public void setFromUserId(String fromUserId) {
        this.fromUserId = fromUserId;
    }

    public String getInitialMessage() {
        return initialMessage;
    }

    public void setInitialMessage(String initialMessage) {
        this.initialMessage = initialMessage;
    }
}