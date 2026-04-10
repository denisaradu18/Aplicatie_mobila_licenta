package com.example.aplicatielicenta.main;

import android.content.pm.PackageManager;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import android.Manifest;
// ... existing code ...
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.app.ActivityCompat;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

// Add notification imports
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import com.example.aplicatielicenta.utils.GridSpacingItemDecoration;

import com.example.aplicatielicenta.R;
import com.example.aplicatielicenta.adapters.ProductAdapter;
import com.example.aplicatielicenta.models.Product;
import com.example.aplicatielicenta.product.ProductDetailActivity;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.List;
import java.util.HashSet;
import java.util.Set;
import java.util.HashMap;
import java.util.Map;
import java.text.SimpleDateFormat;
import java.text.ParseException;
import java.util.Date;
import java.util.Locale;

public class FavoritesActivity extends AppCompatActivity {

    private RecyclerView recyclerView;
    private ProductAdapter productAdapter;
    private List<Product> productList;
    private FirebaseFirestore db;
    private String userId;
    private TextView tvEmptyMessage;
    private FusedLocationProviderClient fusedLocationClient;
    private double userLatitude = 0.0;
    private double userLongitude = 0.0;
    private static final String CHANNEL_ID = "favorite_expiration_channel";
    private static final int NOTIFICATION_ID = 2001;
    private static final long TWO_DAYS_MILLIS = 2 * 24 * 60 * 60 * 1000;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_favorites);

        setupToolbar();
        createNotificationChannel();

        recyclerView = findViewById(R.id.recycler_view);
        tvEmptyMessage = findViewById(R.id.tv_empty_message);

        db = FirebaseFirestore.getInstance();
        userId = FirebaseAuth.getInstance().getCurrentUser().getUid();
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);

        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            fusedLocationClient.getLastLocation()
                    .addOnSuccessListener(location -> {
                        if (location != null) {
                            userLatitude = location.getLatitude();
                            userLongitude = location.getLongitude();
                        }
                        setupRecyclerView();
                    });
        } else {
            setupRecyclerView();
        }
    }

    private void setupRecyclerView() {
        recyclerView.setLayoutManager(new GridLayoutManager(this, 2));
        recyclerView.addItemDecoration(new GridSpacingItemDecoration(16));

        productList = new ArrayList<>();
        productAdapter = new ProductAdapter(productList, userLatitude, userLongitude);

        productAdapter.setOnFavoriteRemovedListener(productId -> {
            for (int i = productList.size() - 1; i >= 0; i--) {
                if (productList.get(i).getId().equals(productId)) {
                    productList.remove(i);
                    break;
                }
            }
            productAdapter.notifyDataSetChanged();

            if (productList.isEmpty()) {
                tvEmptyMessage.setVisibility(View.VISIBLE);
                recyclerView.setVisibility(View.GONE);
            }
        });

        recyclerView.setAdapter(productAdapter);

        loadFavorites();
    }

    private void setupToolbar() {
        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);

        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayShowTitleEnabled(false);
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setHomeButtonEnabled(true);
        }

        TextView toolbarTitle = findViewById(R.id.toolbar_title);
        if (toolbarTitle != null) {
            toolbarTitle.setText("Favorites");
        }
        findViewById(R.id.btn_refresh).setOnClickListener(v -> {
            Toast.makeText(this, "Refreshing favorites...", Toast.LENGTH_SHORT).show();
            cleanupExpiredFavorites();
            loadFavorites();
        });
    }

    private void loadFavorites() {
        db.collection("favorites")
                .whereEqualTo("userId", userId)
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    if (queryDocumentSnapshots.isEmpty()) {
                        tvEmptyMessage.setVisibility(View.VISIBLE);
                        recyclerView.setVisibility(View.GONE);
                        return;
                    }

                    Set<String> productIds = new HashSet<>();
                    Map<String, String> favoriteIdToProductId = new HashMap<>();

                    for (QueryDocumentSnapshot doc : queryDocumentSnapshots) {
                        String favoriteId = doc.getId();
                        String productId = doc.getString("productId");

                        if (productId != null) {
                            productIds.add(productId);
                            favoriteIdToProductId.put(favoriteId, productId);
                        }
                    }

                    if (productIds.isEmpty()) {
                        tvEmptyMessage.setVisibility(View.VISIBLE);
                        recyclerView.setVisibility(View.GONE);
                        return;
                    }

                    List<Product> tempProductList = new ArrayList<>();
                    List<Product> productsExpiringSoon = new ArrayList<>();
                    final int[] productsToLoad = {productIds.size()};
                    final int[] productsLoaded = {0};

                    for (String productId : productIds) {
                        db.collection("products").document(productId)
                                .get()
                                .addOnSuccessListener(productSnapshot -> {
                                    productsLoaded[0]++;

                                    if (productSnapshot.exists()) {
                                        Product product = productSnapshot.toObject(Product.class);
                                        if (product != null) {
                                            if (isProductExpired(product)) {
                                                deleteExpiredFavorite(productId);
                                                Log.d("FavoritesActivity", "Removed expired product from favorites: " + product.getTitle());
                                            } else {
                                                tempProductList.add(product);
                                                if (isProductExpiringSoon(product)) {
                                                    productsExpiringSoon.add(product);
                                                }
                                            }
                                        }
                                    }
                                    else {
                                        deleteExpiredFavorite(productId);
                                    }

                                    if (productsLoaded[0] == productsToLoad[0]) {
                                        updateUI(tempProductList);
                                        if (!productsExpiringSoon.isEmpty()) {
                                            sendExpirationNotifications(productsExpiringSoon);
                                        }
                                    }
                                })
                                .addOnFailureListener(e -> {
                                    productsLoaded[0]++;

                                    if (productsLoaded[0] == productsToLoad[0]) {
                                        updateUI(tempProductList);
                                        if (!productsExpiringSoon.isEmpty()) {
                                            sendExpirationNotifications(productsExpiringSoon);
                                        }
                                    }
                                });
                    }
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(FavoritesActivity.this, "Error loading favorites.", Toast.LENGTH_SHORT).show();
                    tvEmptyMessage.setVisibility(View.VISIBLE);
                    recyclerView.setVisibility(View.GONE);
                });
    }

    private boolean isProductExpired(Product product) {
        try {
            if (product.getPostedAt() != null && product.getListForDays() != null) {
                String listForDays = product.getListForDays();
                if (listForDays.toLowerCase().contains("permanent")) {
                    return false;
                }
                String[] parts = listForDays.split(" ");
                if (parts.length > 0) {
                    int totalDaysListed = Integer.parseInt(parts[0]);

                    long postedTimeMillis = product.getPostedAt().toDate().getTime();
                    long currentTimeMillis = System.currentTimeMillis();
                    long elapsedMillis = currentTimeMillis - postedTimeMillis;

                    long totalListingMillis = totalDaysListed * 24 * 60 * 60 * 1000L;

                    return elapsedMillis > totalListingMillis;
                }
            }

            return false;
        } catch (Exception e) {
            Log.d("FavoritesActivity", "Error checking if product is expired", e);
            return false;
        }
    }

    private void updateUI(List<Product> products) {
        productList.clear();

        if (products.isEmpty()) {
            tvEmptyMessage.setVisibility(View.VISIBLE);
            recyclerView.setVisibility(View.GONE);
        } else {
            tvEmptyMessage.setVisibility(View.GONE);
            recyclerView.setVisibility(View.VISIBLE);
            productList.addAll(products);
            productAdapter.notifyDataSetChanged();
        }
    }

    private void deleteExpiredFavorite(String productId) {
        db.collection("favorites")
                .whereEqualTo("productId", productId)
                .whereEqualTo("userId", userId)
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    for (QueryDocumentSnapshot doc : queryDocumentSnapshots) {
                        db.collection("favorites").document(doc.getId()).delete()
                                .addOnSuccessListener(aVoid -> {
                                    Log.d("FavoritesActivity", "Successfully deleted expired favorite: " + productId);
                                })
                                .addOnFailureListener(e -> {
                                    Log.e("FavoritesActivity", "Failed to delete expired favorite: " + productId, e);
                                });
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e("FavoritesActivity", "Failed to find expired favorite to delete: " + productId, e);
                });
    }

    public void cleanupExpiredFavorites() {
        db.collection("favorites")
                .whereEqualTo("userId", userId)
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    for (QueryDocumentSnapshot doc : queryDocumentSnapshots) {
                        String productId = doc.getString("productId");
                        if (productId != null) {
                            db.collection("products").document(productId)
                                    .get()
                                    .addOnSuccessListener(productSnapshot -> {
                                        if (!productSnapshot.exists()) {
                                            db.collection("favorites").document(doc.getId()).delete();
                                        } else {
                                            Product product = productSnapshot.toObject(Product.class);
                                            if (product != null && isProductExpired(product)) {
                                                db.collection("favorites").document(doc.getId()).delete();
                                            }
                                        }
                                    });
                        }
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e("FavoritesActivity", "Failed to cleanup expired favorites", e);
                });
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadFavorites();
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            CharSequence name = "Favorite Products Expiring";
            String description = "Notifications for favorite products about to expire";
            int importance = NotificationManager.IMPORTANCE_HIGH;

            NotificationChannel channel = new NotificationChannel(CHANNEL_ID, name, importance);
            channel.setDescription(description);

            NotificationManager notificationManager = getSystemService(NotificationManager.class);
            if (notificationManager != null) {
                notificationManager.createNotificationChannel(channel);
            }
        }
    }

    private boolean isProductExpiringSoon(Product product) {
        String expirationDateStr = product.getExpirationDate();
        if (expirationDateStr == null || expirationDateStr.isEmpty()) {
            return false;
        }

        try {
            SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
            Date expirationDate = sdf.parse(expirationDateStr);
            if (expirationDate == null) {
                return false;
            }

            Date now = new Date();
            long timeUntilExpiration = expirationDate.getTime() - now.getTime();
            return timeUntilExpiration > 0 && timeUntilExpiration <= TWO_DAYS_MILLIS;
        } catch (ParseException e) {
            Log.e("FavoritesActivity", "Error parsing expiration date", e);
            return false;
        }
    }

    private void sendExpirationNotifications(List<Product> productsExpiringSoon) {
        if (productsExpiringSoon.isEmpty()) {
            return;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ActivityCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
                    PackageManager.PERMISSION_GRANTED) {
                Log.w("FavoritesActivity", "Notification permission not granted");
                return;
            }
        }

        NotificationManagerCompat notificationManager = NotificationManagerCompat.from(this);

        if (productsExpiringSoon.size() == 1) {
            Product product = productsExpiringSoon.get(0);
            sendSingleProductNotification(product, notificationManager);
        } else {
            sendMultipleProductsNotification(productsExpiringSoon, notificationManager);
        }
    }

    private void sendSingleProductNotification(Product product, NotificationManagerCompat notificationManager) {
        Intent intent = new Intent(this, ProductDetailActivity.class);
        intent.putExtra("PRODUCT_ID", product.getId());
        intent.putExtra("fromNotification", true);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);

        PendingIntent pendingIntent = PendingIntent.getActivity(
                this, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        String contentText = "\"" + product.getTitle() + "\" is about to expire. Hurry up and get it!";

        NotificationCompat.Builder builder = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle("Your favorite product is about to expire!")
                .setContentText(contentText)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(contentText));

        saveNotificationToDatabase(
                "Your favorite product is about to expire!",
                contentText,
                product.getId()
        );

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ActivityCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED) {
                notificationManager.notify(NOTIFICATION_ID + product.getId().hashCode(), builder.build());
                Log.d("FavoritesActivity", "Single product notification sent for: " + product.getTitle());
            } else {
                Log.w("FavoritesActivity", "Notification permission not granted for single product notification");
            }
        } else {
            notificationManager.notify(NOTIFICATION_ID + product.getId().hashCode(), builder.build());
            Log.d("FavoritesActivity", "Single product notification sent for: " + product.getTitle());
        }
    }

    private void sendMultipleProductsNotification(List<Product> products, NotificationManagerCompat notificationManager) {
        Intent intent = new Intent(this, FavoritesActivity.class);
        intent.putExtra("fromNotification", true);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);

        PendingIntent pendingIntent = PendingIntent.getActivity(
                this, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        String contentText = products.size() + " favorite products are about to expire. Hurry up and get them!";

        NotificationCompat.InboxStyle inboxStyle = new NotificationCompat.InboxStyle();
        inboxStyle.setBigContentTitle("Favorite products about to expire:");

        StringBuilder productsList = new StringBuilder();
        for (int i = 0; i < Math.min(products.size(), 5); i++) {
            Product product = products.get(i);
            inboxStyle.addLine("• " + product.getTitle() + " (about to expire)");
            if (i > 0) productsList.append(", ");
            productsList.append(product.getTitle());
        }

        if (products.size() > 5) {
            inboxStyle.addLine("• and " + (products.size() - 5) + " more products...");
        }

        NotificationCompat.Builder builder = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle("Favorite products about to expire!")
                .setContentText(contentText)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)
                .setStyle(inboxStyle);

        saveNotificationToDatabase(
                "Favorite products about to expire!",
                contentText,
                null
        );

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ActivityCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED) {
                notificationManager.notify(NOTIFICATION_ID, builder.build());
                Log.d("FavoritesActivity", "Multiple products notification sent for " + products.size() + " products");
            } else {
                Log.w("FavoritesActivity", "Notification permission not granted for multiple products notification");
            }
        } else {
            notificationManager.notify(NOTIFICATION_ID, builder.build());
            Log.d("FavoritesActivity", "Multiple products notification sent for " + products.size() + " products");
        }
    }

    private void saveNotificationToDatabase(String title, String message, String productId) {
        Map<String, Object> notification = new HashMap<>();
        notification.put("title", title);
        notification.put("message", message);
        notification.put("timestamp", System.currentTimeMillis());
        notification.put("type", "expiration");
        notification.put("toUserId", userId);
        notification.put("fromUserId", "system");
        notification.put("read", false);

        if (productId != null) {
            notification.put("productId", productId);
        }

        db.collection("notifications")
                .add(notification)
                .addOnSuccessListener(documentReference -> {
                    Log.d("FavoritesActivity", "Notification saved to database: " + documentReference.getId());
                })
                .addOnFailureListener(e -> {
                    Log.e("FavoritesActivity", "Failed to save notification to database", e);
                });
    }

    private String calculateDaysLeft(String expirationDateStr) {
        try {
            SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
            Date expirationDate = sdf.parse(expirationDateStr);
            if (expirationDate == null) {
                return "soon";
            }

            Date now = new Date();
            long timeUntilExpiration = expirationDate.getTime() - now.getTime();
            long daysLeft = timeUntilExpiration / (24 * 60 * 60 * 1000);

            if (daysLeft <= 0) {
                return "today";
            } else if (daysLeft == 1) {
                return "tomorrow";
            } else {
                return daysLeft + " days";
            }
        } catch (ParseException e) {
            Log.e("FavoritesActivity", "Error calculating days left", e);
            return "soon";
        }
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }
}