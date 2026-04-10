package com.example.aplicatielicenta.main;

import android.Manifest;
import android.app.Dialog;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;

import com.example.aplicatielicenta.adapters.ProductAdapter;
import com.example.aplicatielicenta.product.AddFoodActivity;
import com.example.aplicatielicenta.product.AddNonFoodActivity;
import com.example.aplicatielicenta.product.ProductDetailActivity;
import com.example.aplicatielicenta.models.Product;
import com.example.aplicatielicenta.R;
import com.example.aplicatielicenta.databinding.ActivityMainBinding;
import com.example.aplicatielicenta.models.Product;
import com.example.aplicatielicenta.utils.CustomToast;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.firebase.messaging.FirebaseMessaging;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class MainActivity extends AppCompatActivity {

    private ActivityMainBinding binding;
    private static final int LOCATION_PERMISSION_REQUEST_CODE = 1000;
    private static final String CHANNEL_ID = "favorite_expiration_channel";
    private static final int NOTIFICATION_ID = 1001;
    private static final long TWO_DAYS_MILLIS = 2 * 24 * 60 * 60 * 1000;
    private FirebaseFirestore db;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        db = FirebaseFirestore.getInstance();
        replaceFragment(new HomeFragment());
        CustomToast.showSuccess(this, "Welcome to the NoWaste app!");
        binding.bottomNavigationView.setBackground(null);

        binding.bottomNavigationView.setOnItemSelectedListener(item -> {
            int itemId = item.getItemId();
            if (itemId == R.id.home) {
                HomeFragment homeFragment = new HomeFragment();
                Bundle bundle = new Bundle();
                homeFragment.setArguments(bundle);
                FragmentManager fragmentManager = getSupportFragmentManager();
                FragmentTransaction fragmentTransaction = fragmentManager.beginTransaction();
                fragmentTransaction.replace(R.id.container, homeFragment);
                fragmentTransaction.commit();
                CustomToast.showInfo(this, "Explore the available products");
                return true;
            } else if (itemId == R.id.map) {
                replaceFragment(new MapFragment());
                CustomToast.showInfo(this, "See nearby offers");
                return true;
            } else if (itemId == R.id.inbox) {
                replaceFragment(new FragmentInbox());
                CustomToast.showInfo(this, "Check your messages");
                return true;
            } else if (itemId == R.id.account) {
                replaceFragment(new AccountFragment());
                CustomToast.showInfo(this, "Welcome to your account");
                return true;
            }
            return false;

        });

        binding.fab.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showProductTypeDialog();
            }
        });

        FirebaseMessaging.getInstance().getToken()
                .addOnCompleteListener(task -> {
                    if (!task.isSuccessful()) {
                        Log.w("FCM", "Fetching FCM registration token failed", task.getException());
                        return;
                    }
                    String token = task.getResult();
                    Log.d("FCM", "FCM Token: " + token);

                    FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
                    if (user != null) {
                        db.collection("users").document(user.getUid())
                                .update("fcmToken", token)
                                .addOnSuccessListener(aVoid -> Log.d("FCM", "Token saved successfully"))
                                .addOnFailureListener(e -> Log.e("FCM", "Failed to save token", e));
                    }
                });

        setupToolbar();
    }

    private void setupToolbar() {
        checkFavoritesExpiringSoon();
    }

    private void checkFavoritesExpiringSoon() {
        Log.d("MainActivity", "Checking favorites expiring soon");

        createNotificationChannel();

        String currentUserId = FirebaseAuth.getInstance().getCurrentUser().getUid();

        db.collection("favorites")
                .whereEqualTo("userId", currentUserId)
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    if (queryDocumentSnapshots.isEmpty()) {
                        return;
                    }
                    Set<String> productIds = new HashSet<>();
                    for (QueryDocumentSnapshot doc : queryDocumentSnapshots) {
                        String productId = doc.getString("productId");
                        if (productId != null) {
                            productIds.add(productId);
                        }
                    }

                    for (String productId : productIds) {
                        checkProductExpiration(productId);
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e("MainActivity", "Error checking favorites", e);
                });
    }

    private void checkProductExpiration(String productId) {
        db.collection("products").document(productId)
                .get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (!documentSnapshot.exists()) {
                        return;
                    }

                    Product product = documentSnapshot.toObject(Product.class);
                    if (product == null) {
                        return;
                    }

                    product.setId(productId);

                    if (isAboutToExpire(product)) {
                        Log.d("MainActivity", "Product about to expire: " + product.getTitle());
                        sendExpirationNotification(product);
                    }
                });
    }


    private boolean isAboutToExpire(Product product) {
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
            Log.e("MainActivity", "Error parsing expiration date", e);
            return false;
        }
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            CharSequence name = "Favorite Expiration";
            String description = "Notifications for favorite products about to expire";
            int importance = NotificationManager.IMPORTANCE_HIGH;

            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, name, importance);
            channel.setDescription(description);

            NotificationManager notificationManager = getSystemService(NotificationManager.class);
            if (notificationManager != null) {
                notificationManager.createNotificationChannel(channel);
            }
        }
    }


    private void sendExpirationNotification(Product product) {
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
                .setAutoCancel(true);

        saveNotificationToDatabase(
                "Your favorite product is about to expire!",
                contentText,
                product.getId()
        );

        NotificationManagerCompat notificationManager = NotificationManagerCompat.from(this);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
                    PackageManager.PERMISSION_GRANTED) {
                return;
            }
        }

        notificationManager.notify(NOTIFICATION_ID + product.getId().hashCode(), builder.build());
        Log.d("MainActivity", "Notification sent for product: " + product.getTitle());
    }

    private void saveNotificationToDatabase(String title, String message, String productId) {
        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            return;
        }

        String userId = FirebaseAuth.getInstance().getCurrentUser().getUid();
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
                    Log.d("MainActivity", "Notification saved to database: " + documentReference.getId());
                })
                .addOnFailureListener(e -> {
                    Log.e("MainActivity", "Failed to save notification to database", e);
                });
    }

    private void showProductTypeDialog() {
        try {
            Dialog dialog = new Dialog(this);
            dialog.setContentView(R.layout.dialog_product_type);
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
            dialog.setCancelable(true);

            View foodOption = dialog.findViewById(R.id.food_option);
            View nonFoodOption = dialog.findViewById(R.id.non_food_option);

            foodOption.setOnClickListener(v -> {
                Intent intent = new Intent(MainActivity.this, AddFoodActivity.class);
                startActivity(intent);
                CustomToast.showSuccess(MainActivity.this, "Add a food product");
                dialog.dismiss();
            });

            nonFoodOption.setOnClickListener(v -> {
                Intent intent = new Intent(MainActivity.this, AddNonFoodActivity.class);
                startActivity(intent);
                CustomToast.showSuccess(MainActivity.this, "Add a non-food product");
                dialog.dismiss();

            });

            dialog.show();

        } catch (Exception e) {
            Log.e("MainActivity", "Error showing custom dialog", e);
            showSimpleProductDialog();
        }
    }

    private void showSimpleProductDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Alege tipul produsului");
        builder.setMessage("Ce tip de produs vrei să adaugi?");

        builder.setPositiveButton("Food product", (dialog, which) -> {
            Intent intent = new Intent(MainActivity.this, AddFoodActivity.class);
            startActivity(intent);
            CustomToast.showSuccess(MainActivity.this, "Add a food product");
        });

        builder.setNeutralButton("Non-food product", (dialog, which) -> {
            Intent intent = new Intent(MainActivity.this, AddNonFoodActivity.class);
            startActivity(intent);
            CustomToast.showSuccess(MainActivity.this, "Add a non-food product");
        });


        builder.setNegativeButton("Anulare", null);
        builder.create().show();
    }

    private void replaceFragment(Fragment fragment) {
        FragmentManager fragmentManager = getSupportFragmentManager();
        FragmentTransaction fragmentTransaction = fragmentManager.beginTransaction();
        fragmentTransaction.replace(R.id.container, fragment);
        fragmentTransaction.commit();
    }
}