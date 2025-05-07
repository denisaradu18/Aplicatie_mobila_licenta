package com.example.aplicatielicenta.admin;

public class AdminUserModel {
    private String userId;
    private String name;
    private String email;
    private String profileImageUrl;
    private boolean isAdmin;
    private boolean isBanned;

    public AdminUserModel() {
        // Firebase needs empty constructor
    }

    public AdminUserModel(String userId, String name, String email, String profileImageUrl, boolean isAdmin, boolean isBanned) {
        this.userId = userId;
        this.name = name;
        this.email = email;
        this.profileImageUrl = profileImageUrl;
        this.isAdmin = isAdmin;
        this.isBanned = isBanned;
    }

    public String getUserId() {
        return userId;
    }

    public String getName() {
        return name != null ? name : "Unknown";
    }

    public String getEmail() {
        return email != null ? email : "Unknown";
    }

    public String getProfileImageUrl() {
        return profileImageUrl;
    }

    public boolean isAdmin() {
        return isAdmin;
    }

    public boolean isBanned() {
        return isBanned;
    }

    public void setAdmin(boolean admin) {
        isAdmin = admin;
    }

    public void setBanned(boolean banned) {
        isBanned = banned;
    }
}
