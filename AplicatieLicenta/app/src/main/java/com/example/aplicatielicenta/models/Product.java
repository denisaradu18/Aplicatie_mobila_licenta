package com.example.aplicatielicenta.models;

import com.google.firebase.Timestamp;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class Product {
    private String id;
    private String title;
    private String description;
    private String username;
    private String pickupTimes;
    private String pickupInstructions;
    private String expirationDate;
    private String categoryType;
    private String mainCategory;
    private String subcategory;
    private double latitude;
    private double longitude;
    private List<String> imageUrls;
    private String userId;
    private String quantity;
    private String listForDays;
    private com.google.firebase.Timestamp postedAt;
    private Boolean isAvailable;
    private double carbonSaved;
    private double waterSaved;
    private double energySaved;

    public Product() {
        this.imageUrls = new ArrayList<>();
        this.isAvailable = true;
    }

    public Product(String id, String title, String description, String expirationDate,
                   String pickupTimes, String pickupInstructions,
                   String categoryType, String mainCategory, String subcategory,
                   double latitude, double longitude, List<String> imageUrls, String username) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.expirationDate = expirationDate;
        this.pickupTimes = pickupTimes;
        this.pickupInstructions = pickupInstructions;
        this.categoryType = categoryType;
        this.mainCategory = mainCategory;
        this.subcategory = subcategory;
        this.latitude = latitude;
        this.longitude = longitude;
        this.imageUrls = imageUrls != null ? imageUrls : new ArrayList<>();
        this.username = username;
        this.userId = null;
    }

    public Product(String id, String title, String description, String username,
                   String pickupTimes, String pickupInstructions, String expirationDate,
                   String categoryType, String mainCategory, String subcategory,
                   double latitude, double longitude, List<String> imageUrls,
                   String userId, String quantity, String listForDays, Timestamp postedAt) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.username = username;
        this.pickupTimes = pickupTimes;
        this.pickupInstructions = pickupInstructions;
        this.expirationDate = expirationDate;
        this.categoryType = categoryType;
        this.mainCategory = mainCategory;
        this.subcategory = subcategory;
        this.latitude = latitude;
        this.longitude = longitude;
        this.imageUrls = imageUrls != null ? imageUrls : new ArrayList<>();
        this.userId = userId;
        this.quantity = quantity;
        this.listForDays = listForDays;
        this.postedAt = postedAt;
    }

    public boolean isExpired() {
        if (expirationDate == null || expirationDate.isEmpty()) return false;
        try {
            SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
            Date expDate = sdf.parse(expirationDate);
            return expDate != null && expDate.before(new Date());
        } catch (ParseException e) {
            return false;
        }
    }

    public boolean isListingExpired() {
        if (postedAt == null || listForDays == null || listForDays.isEmpty()) {
            return false;
        }

        try {
            String[] parts = listForDays.split(" ");
            if (parts.length == 0) return false;
            if (listForDays.toLowerCase().contains("permanent")) {
                return false;
            }

            int daysListed = Integer.parseInt(parts[0]);

            Date postedDate = postedAt.toDate();
            Date currentDate = new Date();
            long listingPeriodMillis = daysListed * 24 * 60 * 60 * 1000L;
            Date listingExpirationDate = new Date(postedDate.getTime() + listingPeriodMillis);

            return currentDate.after(listingExpirationDate);
        } catch (Exception e) {
            return false;
        }
    }

    public boolean isAvailable() {
        return Boolean.TRUE.equals(this.isAvailable) && !isExpired() && !isListingExpired();
    }
    public Boolean getIsAvailable() {
        return isAvailable;
    }

    public void setIsAvailable(Boolean isAvailable) {
        this.isAvailable = isAvailable;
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

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPickupTimes() {
        return pickupTimes;
    }

    public void setPickupTimes(String pickupTimes) {
        this.pickupTimes = pickupTimes;
    }

    public String getPickupInstructions() {
        return pickupInstructions;
    }

    public void setPickupInstructions(String pickupInstructions) {
        this.pickupInstructions = pickupInstructions;
    }

    public String getExpirationDate() {
        return expirationDate;
    }

    public void setExpirationDate(String expirationDate) {
        this.expirationDate = expirationDate;
    }

    public String getCategoryType() {
        return categoryType;
    }

    public void setCategoryType(String categoryType) {
        this.categoryType = categoryType;
    }

    public String getMainCategory() {
        return mainCategory;
    }

    public void setMainCategory(String mainCategory) {
        this.mainCategory = mainCategory;
    }

    public String getSubcategory() {
        return subcategory;
    }

    public void setSubcategory(String subcategory) {
        this.subcategory = subcategory;
    }

    public double getLatitude() {
        return latitude;
    }

    public void setLatitude(double latitude) {
        this.latitude = latitude;
    }

    public double getLongitude() {
        return longitude;
    }

    public void setLongitude(double longitude) {
        this.longitude = longitude;
    }

    public List<String> getImageUrls() {
        return imageUrls;
    }

    public void setImageUrls(List<String> imageUrls) {
        this.imageUrls = imageUrls != null ? imageUrls : new ArrayList<>();
    }

    public String getImageUrl() {
        if (imageUrls != null && !imageUrls.isEmpty()) {
            return imageUrls.get(0);
        }
        return null;
    }

    public void setImageUrl(String imageUrl) {
        if (this.imageUrls == null) {
            this.imageUrls = new ArrayList<>();
        }
        if (imageUrl != null && !imageUrl.isEmpty()) {
            if (this.imageUrls.isEmpty()) {
                this.imageUrls.add(imageUrl);
            } else {
                this.imageUrls.set(0, imageUrl);
            }
        }
    }

    public void addImageUrl(String imageUrl) {
        if (this.imageUrls == null) {
            this.imageUrls = new ArrayList<>();
        }
        if (imageUrl != null && !imageUrl.isEmpty()) {
            this.imageUrls.add(imageUrl);
        }
    }

    public String getQuantity() {
        return quantity;
    }

    public void setQuantity(String quantity) {
        this.quantity = quantity;
    }

    public String getListForDays() {
        return listForDays;
    }

    public void setListForDays(String listForDays) {
        this.listForDays = listForDays;
    }

    public Timestamp getPostedAt() {
        return postedAt;
    }

    public void setPostedAt(Timestamp postedAt) {
        this.postedAt = postedAt;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public double getCarbonSaved() {
        return carbonSaved;
    }

    public void setCarbonSaved(double carbonSaved) {
        this.carbonSaved = carbonSaved;
    }

    public double getWaterSaved() {
        return waterSaved;
    }

    public void setWaterSaved(double waterSaved) {
        this.waterSaved = waterSaved;
    }

    public double getEnergySaved() {
        return energySaved;
    }

    public void setEnergySaved(double energySaved) {
        this.energySaved = energySaved;
    }

    public String getCategory() {
        return categoryType;
    }

    public void setCategory(String category) {
        this.categoryType = category;
    }
}
