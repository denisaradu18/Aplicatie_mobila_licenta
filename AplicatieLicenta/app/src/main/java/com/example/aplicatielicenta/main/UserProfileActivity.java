package com.example.aplicatielicenta.main;

import android.content.pm.PackageManager;
import android.os.Bundle;
import android.util.Log;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.ImageView;
import android.widget.Toast;
import android.Manifest;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.example.aplicatielicenta.R;
import com.example.aplicatielicenta.adapters.ProductAdapter;
import com.example.aplicatielicenta.models.Product;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.List;

public class UserProfileActivity extends AppCompatActivity {

    private FirebaseFirestore db;
    private String userId;
    private LinearLayout badgeContainer;

    private TextView tvUsername, tvRating, tvReviewsCount, tvProductsOffered, tvProductsTaken;
    private ImageView ivProfile;
    private RecyclerView rvUserProducts;
    private ProductAdapter productAdapter;
    private List<Product> userProducts = new ArrayList<>();

    private static final String TAG = "UserProfileActivity";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_user_profile);

        db = FirebaseFirestore.getInstance();
        userId = getIntent().getStringExtra("USER_ID");

        if (userId == null) {
            Toast.makeText(this, "No user ID provided", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        initUI();
        getLastKnownLocation();
        loadUserInfo();
        loadUserFeedback();
        loadUserProducts();
        loadUserImpact();
    }

    private void initUI() {
        tvUsername = findViewById(R.id.tv_username);
        tvRating = findViewById(R.id.tv_rating);
        tvReviewsCount = findViewById(R.id.tv_reviews_count);
        tvProductsOffered = findViewById(R.id.tv_products_offered);
        tvProductsTaken = findViewById(R.id.tv_products_taken);
        ivProfile = findViewById(R.id.iv_profile);
        rvUserProducts = findViewById(R.id.rv_user_products);

        rvUserProducts.setLayoutManager(new GridLayoutManager(this, 2));
        badgeContainer = findViewById(R.id.badge_container);


        productAdapter = new ProductAdapter(userProducts, 0.0, 0.0);
        rvUserProducts.setAdapter(productAdapter);

        Log.d(TAG, "RecyclerView și adapter inițializate");
    }

    private void loadUserInfo() {
        db.collection("users").document(userId).get()
                .addOnSuccessListener(doc -> {
                    String username = doc.getString("username");
                    String avatarUrl = doc.getString("avatar");

                    tvUsername.setText(username != null ? username : "Unknown");
                    if (avatarUrl != null && !avatarUrl.isEmpty()) {
                        Glide.with(this).load(avatarUrl).into(ivProfile);
                    }

                    Log.d(TAG, "✅ Informații utilizator încărcate: " + username);
                })
                .addOnFailureListener(e -> Log.e(TAG, "❌ Error loading user info", e));
    }
    private void addBadgeImage(int drawableResId, String contentDescription) {
        ImageView badgeView = new ImageView(this);
        badgeView.setImageResource(drawableResId);
        badgeView.setContentDescription(contentDescription);

        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(140, 140); // Poți ajusta dimensiunea
        layoutParams.setMargins(16, 8, 16, 8);
        badgeView.setLayoutParams(layoutParams);

        badgeContainer.addView(badgeView);
    }

    private void getLastKnownLocation() {
        FusedLocationProviderClient locationClient = LocationServices.getFusedLocationProviderClient(this);
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.ACCESS_FINE_LOCATION}, 1);
            return;
        }

        locationClient.getLastLocation().addOnSuccessListener(location -> {
            if (location != null) {
                double lat = location.getLatitude();
                double lng = location.getLongitude();
                productAdapter.setUserLocation(lat, lng); // ✅ setează în adapter
                Log.d(TAG, "✅ Locația utilizatorului setată: " + lat + ", " + lng);
            } else {
                Log.w(TAG, "⚠️ Nu s-a putut obține locația.");
            }
        });
    }


    private void loadUserFeedback() {
        db.collection("feedback")
                .whereEqualTo("receiverUserId", userId)
                .get()
                .addOnSuccessListener(snapshot -> {
                    int total = snapshot.size();
                    float sum = 0f;

                    for (DocumentSnapshot doc : snapshot.getDocuments()) {
                        Number rating = doc.getDouble("rating");
                        if (rating != null) {
                            sum += rating.floatValue();
                        }
                    }

                    float avg = total > 0 ? sum / total : 0f;
                    tvRating.setText(String.format("⭐ %.1f", avg));
                    tvReviewsCount.setText("(" + total + " reviews)");

                    Log.d(TAG, "✅ Feedback utilizator încărcat: " + avg + " din " + total + " recenzii");
                })
                .addOnFailureListener(e -> Log.e(TAG, "❌ Error loading feedback", e));
    }

    private void loadUserProducts() {
        Log.d(TAG, "Începe încărcarea produselor pentru utilizatorul: " + userId);

        db.collection("products")
                .whereEqualTo("userId", userId)
                .get()
                .addOnSuccessListener(snapshot -> {
                    userProducts.clear();
                    Log.d(TAG, "Query reușit. Număr de produse găsite: " + snapshot.size());

                    for (DocumentSnapshot doc : snapshot.getDocuments()) {
                        try {
                            Product product = doc.toObject(Product.class);
                            if (product != null) {
                                product.setId(doc.getId());

                                Boolean isAvailable = doc.getBoolean("isAvailable");

                                // Adaugă doar produsele disponibile (sau dacă lipsesc, consideră-le disponibile)
                                if (isAvailable == null || isAvailable) {
                                    userProducts.add(product);
                                    Log.d(TAG, "✅ Produs adăugat: " + product.getTitle());
                                }
                            } else {
                                Log.e(TAG, "❌ Produs null pentru documentul: " + doc.getId());
                            }
                        } catch (Exception e) {
                            Log.e(TAG, "❌ Eroare la procesarea produsului: " + doc.getId(), e);
                        }
                    }

                    Log.d(TAG, "Total produse adăugate în listă: " + userProducts.size());
                    productAdapter.updateList(userProducts); // actualizează lista în adapter
                    productAdapter.loadFavorites();          // abia acum încarcă favoritele

                    if (userProducts.isEmpty()) {
                        Toast.makeText(this, "Nu există produse disponibile", Toast.LENGTH_SHORT).show();
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "❌ Error loading user products", e);
                    Toast.makeText(this, "Eroare la încărcarea produselor", Toast.LENGTH_SHORT).show();
                });
    }

    private void loadUserImpact() {
        db.collection("transactions")
                .whereEqualTo("sellerId", userId)
                .whereEqualTo("status", "completed")
                .get()
                .addOnSuccessListener(snapshot -> {
                    int offeredCount = snapshot.size();
                    tvProductsOffered.setText("Offered: " + offeredCount);
                    Log.d(TAG, "✅ Impact utilizator (oferite): " + offeredCount);

                    db.collection("transactions")
                            .whereEqualTo("buyerId", userId)
                            .whereEqualTo("status", "completed")
                            .get()
                            .addOnSuccessListener(snapshot2 -> {
                                int takenCount = snapshot2.size();
                                tvProductsTaken.setText("Taken: " + takenCount);
                                Log.d(TAG, "✅ Impact utilizator (preluate): " + takenCount);

                                // ✅ După ambele query-uri, evaluăm badge-urile
                                evaluateAndAddBadges(offeredCount, takenCount);
                            });
                })
                .addOnFailureListener(e -> Log.e(TAG, "❌ Error loading user impact", e));
    }
    private void evaluateAndAddBadges(int offered, int taken) {
        badgeContainer.removeAllViews();

        // ♻️ Recycler: minim 3 produse oferite
        if (offered >= 3) {
            addBadgeImage(R.drawable.ic_badge_recycler, "Recycler");
        }

        // 📦 Sharer: minim 5 produse oferite
        if (offered >= 5) {
            addBadgeImage(R.drawable.ic_badge_sharer, "Sharer");
        }

        // 🔁 Streak: 3 tranzacții totale
        if ((offered + taken) >= 3) {
            addBadgeImage(R.drawable.ic_badge_streak, "Streak");
        }

        // 💚 Favorite (feedback de 5 stele)
        db.collection("feedback")
                .whereEqualTo("receiverUserId", userId)
                .get()
                .addOnSuccessListener(snapshot -> {
                    int fiveStars = 0;
                    float sum = 0f;

                    for (DocumentSnapshot doc : snapshot.getDocuments()) {
                        Double rating = doc.getDouble("rating");
                        if (rating != null) {
                            sum += rating;
                            if (rating == 5.0) fiveStars++;
                        }
                    }

                    float avg = snapshot.size() > 0 ? sum / snapshot.size() : 0f;

                    // ❤️ Favorite badge
                    if (fiveStars >= 3) {
                        addBadgeImage(R.drawable.ic_badge_favorite, "Favorite");
                    }

                    // 🏆 TopUser
                    if ((offered + taken) >= 10 && avg >= 4.5) {
                        addBadgeImage(R.drawable.ic_badge_topuser, "Top User");
                    }

                    // 🌱 Impact badge
                    if (offered >= 5 && avg >= 4.0) {
                        addBadgeImage(R.drawable.ic_badge_impact, "Impact");
                    }
                });
    }


}