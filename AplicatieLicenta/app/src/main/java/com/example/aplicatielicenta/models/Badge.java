package com.example.aplicatielicenta.models;

import java.io.Serializable;

public class Badge implements Serializable {
    private String id;
    private String title;
    private String description;
    private boolean isEarned;
    private int progress;
    private int maxProgress;
    private int iconResource;

    public Badge() {
        // Empty constructor for Firebase
    }

    public Badge(String id, String title, String description, boolean isEarned, int progress, int maxProgress, int iconResource) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.isEarned = isEarned;
        this.progress = progress;
        this.maxProgress = maxProgress;
        this.iconResource = iconResource;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public boolean isEarned() {
        return isEarned;
    }

    public void setEarned(boolean earned) {
        isEarned = earned;
    }

    public int getProgress() {
        return progress;
    }

    public void setProgress(int progress) {
        this.progress = progress;
    }

    public int getMaxProgress() {
        return maxProgress;
    }

    public void setMaxProgress(int maxProgress) {
        this.maxProgress = maxProgress;
    }

    public int getIconResource() {
        return iconResource;
    }

    public void setIconResource(int iconResource) {
        this.iconResource = iconResource;
    }

    public int getProgressPercent() {
        return (maxProgress > 0) ? (progress * 100 / maxProgress) : 0;
    }
}