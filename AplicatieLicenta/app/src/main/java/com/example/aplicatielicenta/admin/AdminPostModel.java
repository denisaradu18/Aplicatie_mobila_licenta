package com.example.aplicatielicenta.admin;

import java.util.Date;

public class AdminPostModel {
    private String postId;
    private String title;
    private String description;
    private String category;
    private String imageUrl;
    private Date createdAt;
    private boolean isActive;
    private String userId;
    private String userName;
    private int reportsCount;

    public AdminPostModel() {}

    public AdminPostModel(String postId, String title, String description, String category,
                          String imageUrl, Date createdAt, boolean isActive,
                          String userId, String userName, int reportsCount) {
        this.postId = postId;
        this.title = title;
        this.description = description;
        this.category = category;
        this.imageUrl = imageUrl;
        this.createdAt = createdAt;
        this.isActive = isActive;
        this.userId = userId;
        this.userName = userName;
        this.reportsCount = reportsCount;
    }

    // Getters & Setters

    public String getPostId() { return postId; }
    public void setPostId(String postId) { this.postId = postId; }

    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public String getCategory() { return category; }
    public String getImageUrl() { return imageUrl; }
    public Date getCreatedAt() { return createdAt; }
    public boolean isActive() { return isActive; }
    public String getUserId() { return userId; }
    public String getUserName() { return userName; }
    public int getReportsCount() { return reportsCount; }

    public void setTitle(String title) { this.title = title; }
    public void setDescription(String description) { this.description = description; }
    public void setCategory(String category) { this.category = category; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }
    public void setCreatedAt(Date createdAt) { this.createdAt = createdAt; }
    public void setActive(boolean active) { isActive = active; }
    public void setUserId(String userId) { this.userId = userId; }
    public void setUserName(String userName) { this.userName = userName; }
    public void setReportsCount(int reportsCount) { this.reportsCount = reportsCount; }
}
