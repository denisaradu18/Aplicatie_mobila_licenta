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
    private String category;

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
        this.category = getCategoryFromId(id);
    }

    public Badge(String id, String title, String description, boolean isEarned, int progress, int maxProgress, int iconResource, String category) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.isEarned = isEarned;
        this.progress = progress;
        this.maxProgress = maxProgress;
        this.iconResource = iconResource;
        this.category = category;
    }

    private String getCategoryFromId(String id) {
        if (id.equals("recycler") || id.equals("eco_hero") || id.equals("zero_waste")) {
            return "Sustainability";
        } else if (id.equals("sharer") || id.equals("loved") || id.equals("trusted") || id.equals("community_leader")) {
            return "Community";
        } else if (id.equals("streak") || id.equals("super_streak")) {
            return "Activity";
        } else if (id.equals("impact") || id.equals("topuser") || id.equals("food_saver")) {
            return "Impact";
        } else if (id.equals("early_bird")) {
            return "Special";
        }
        return "Other";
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

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public int getProgressPercent() {
        return (maxProgress > 0) ? (progress * 100 / maxProgress) : 0;
    }
}