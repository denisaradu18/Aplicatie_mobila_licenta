package com.example.aplicatielicenta.main;

import android.Manifest;
import android.app.ProgressDialog;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.aplicatielicenta.utils.GridSpacingItemDecoration;
import com.example.aplicatielicenta.R;
import com.example.aplicatielicenta.adapters.ProductAdapter;
import com.example.aplicatielicenta.models.Product;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class MyListingsActivity extends AppCompatActivity {

    private static final String TAG = "MyListingsActivity";
    private static final int LOCATION_PERMISSION_REQUEST_CODE = 1001;
    private RecyclerView rvActiveListings, rvExpiredListings;
    private ProductAdapter activeAdapter, expiredAdapter;
    private List<Product> activeList = new ArrayList<>();
    private List<Product> expiredList = new ArrayList<>();
    private TextView tvEmptyMessage, tvActiveHeader, tvExpiredHeader;
    private boolean isDestroyed = false;
    private ProgressDialog progressDialog;
    private FusedLocationProviderClient fusedLocationClient;
    private double userLatitude = 0.0;
    private double userLongitude = 0.0;
    private boolean locationPermissionGranted = false;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_my_listings);
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);

        setupUI();

        requestLocationPermission();

        String userId = FirebaseAuth.getInstance().getCurrentUser() != null ?
                FirebaseAuth.getInstance().getCurrentUser().getUid() : null;

        if (userId != null) {
            showProgressDialog();
            getUserLocation(() -> loadUserListings(userId));
        } else {
            tvEmptyMessage.setText("Please sign in to view your listings");
            tvEmptyMessage.setVisibility(View.VISIBLE);
        }
    }

    private void setupUI() {
        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle("My Listings");
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        tvEmptyMessage = findViewById(R.id.tv_empty_message);
        tvActiveHeader = findViewById(R.id.tv_active_header);
        tvExpiredHeader = findViewById(R.id.tv_expired_header);

        rvActiveListings = findViewById(R.id.rv_active_listings);
        rvExpiredListings = findViewById(R.id.rv_inactive_listings);

        setupRecyclerViews();
        hideAllSections();
    }

    private void setupRecyclerViews() {
        rvActiveListings.setLayoutManager(new GridLayoutManager(this, 2));
        activeAdapter = new ProductAdapter(activeList, userLatitude, userLongitude);
        rvActiveListings.setAdapter(activeAdapter);

        int spacing = getResources().getDimensionPixelSize(R.dimen.grid_spacing);
        rvActiveListings.addItemDecoration(new GridSpacingItemDecoration(spacing));

        rvExpiredListings.setLayoutManager(new GridLayoutManager(this, 2));
        expiredAdapter = new ProductAdapter(expiredList, userLatitude, userLongitude);
        rvExpiredListings.setAdapter(expiredAdapter);
        rvExpiredListings.addItemDecoration(new GridSpacingItemDecoration(spacing));
    }

    private void hideAllSections() {
        tvEmptyMessage.setVisibility(View.VISIBLE);
        tvEmptyMessage.setText("Loading your listings...");

        tvActiveHeader.setVisibility(View.GONE);
        rvActiveListings.setVisibility(View.GONE);

        tvExpiredHeader.setVisibility(View.GONE);
        rvExpiredListings.setVisibility(View.GONE);
    }

    private void requestLocationPermission() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.ACCESS_FINE_LOCATION},
                    LOCATION_PERMISSION_REQUEST_CODE);
        } else {
            locationPermissionGranted = true;
        }
    }

    private void getUserLocation(Runnable onLocationObtained) {
        if (!locationPermissionGranted) {
            Log.d(TAG, "Location permission not granted, using default location");
            userLatitude = 44.4268;
            userLongitude = 26.1025;
            onLocationObtained.run();
            return;
        }

        try {
            fusedLocationClient.getLastLocation()
                    .addOnSuccessListener(location -> {
                        if (location != null) {
                            userLatitude = location.getLatitude();
                            userLongitude = location.getLongitude();
                            Log.d(TAG, "User location obtained: " + userLatitude + ", " + userLongitude);
                        } else {
                            userLatitude = 44.4268;
                            userLongitude = 26.1025;
                            Log.d(TAG, "Using fallback location: Bucharest");
                        }

                        if (activeAdapter != null) {
                            activeAdapter.setUserLocation(userLatitude, userLongitude);
                        }
                        if (expiredAdapter != null) {
                            expiredAdapter.setUserLocation(userLatitude, userLongitude);
                        }

                        onLocationObtained.run();
                    })
                    .addOnFailureListener(e -> {
                        Log.e(TAG, "Failed to get location", e);
                        userLatitude = 44.4268;
                        userLongitude = 26.1025;

                        if (activeAdapter != null) {
                            activeAdapter.setUserLocation(userLatitude, userLongitude);
                        }
                        if (expiredAdapter != null) {
                            expiredAdapter.setUserLocation(userLatitude, userLongitude);
                        }

                        onLocationObtained.run();
                    });
        } catch (SecurityException e) {
            Log.e(TAG, "Security exception getting location", e);
            userLatitude = 44.4268;
            userLongitude = 26.1025;
            onLocationObtained.run();
        }
    }

    private void loadUserListings(String userId) {
        Log.d(TAG, "Loading listings for user: " + userId);

        FirebaseFirestore.getInstance().collection("products")
                .whereEqualTo("userId", userId)
                .get()
                .addOnSuccessListener(querySnapshot -> {
                    if (isDestroyed) return;

                    activeList.clear();
                    expiredList.clear();

                    Log.d(TAG, "Found " + querySnapshot.size() + " total listings");

                    for (QueryDocumentSnapshot doc : querySnapshot) {
                        try {
                            Product product = doc.toObject(Product.class);
                            if (product != null) {
                                product.setId(doc.getId());
                                Log.d(TAG, "Processing product: " + product.getTitle());
                                Log.d(TAG, "- isAvailable flag: " + product.getIsAvailable());
                                Log.d(TAG, "- isExpired(): " + product.isExpired());
                                Log.d(TAG, "- isListingExpired(): " + product.isListingExpired());
                                Log.d(TAG, "- expirationDate: " + product.getExpirationDate());
                                Log.d(TAG, "- listForDays: " + product.getListForDays());
                                Log.d(TAG, "- postedAt: " + product.getPostedAt());

                                if (isProductActive(product)) {
                                    activeList.add(product);
                                    Log.d(TAG, "Added active product: " + product.getTitle());
                                } else {
                                    expiredList.add(product);
                                    Log.d(TAG, "Added expired product: " + product.getTitle());
                                }
                            }
                        } catch (Exception e) {
                            Log.e(TAG, "Error processing product " + doc.getId(), e);
                        }
                    }
                    sortProductLists();
                    runOnUiThread(this::updateUI);
                })
                .addOnFailureListener(e -> {
                    if (isDestroyed) return;

                    Log.e(TAG, "Error loading listings", e);
                    runOnUiThread(() -> {
                        dismissProgressDialog();
                        tvEmptyMessage.setText("Error loading your listings. Please try again.");
                        tvEmptyMessage.setVisibility(View.VISIBLE);
                        Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    });
                });
    }

    private boolean isProductActive(Product product) {

        Log.d(TAG, "Checking if product is active: " + product.getTitle());

        Boolean isAvailableFlag = product.getIsAvailable();
        Log.d(TAG, "- Available flag: " + isAvailableFlag);

        if (!Boolean.TRUE.equals(isAvailableFlag)) {
            Log.d(TAG, "Product " + product.getTitle() + " marked as unavailable by user");
            return false;
        }

        String categoryType = product.getCategoryType();
        boolean isFoodItem = "Food".equalsIgnoreCase(categoryType);
        Log.d(TAG, "- Category type: " + categoryType + " (is food: " + isFoodItem + ")");

        if (isFoodItem && product.isExpired()) {
            Log.d(TAG, "Product " + product.getTitle() + " (food item) has expired");
            return false;
        }
        if (product.isListingExpired()) {
            Log.d(TAG, "Product " + product.getTitle() + " listing period has expired");
            return false;
        }

        Log.d(TAG, "Product " + product.getTitle() + " is active");
        return true;
    }

    private void sortProductLists() {
        Collections.sort(activeList, (p1, p2) -> {
            if (p1.getPostedAt() == null) return 1;
            if (p2.getPostedAt() == null) return -1;
            return p2.getPostedAt().compareTo(p1.getPostedAt());
        });

        Collections.sort(expiredList, (p1, p2) -> {
            boolean p1Expired = p1.isExpired() || p1.isListingExpired();
            boolean p2Expired = p2.isExpired() || p2.isListingExpired();

            if (p1Expired && !p2Expired) return 1;
            if (!p1Expired && p2Expired) return -1;

            if (p1.getPostedAt() == null) return 1;
            if (p2.getPostedAt() == null) return -1;
            return p2.getPostedAt().compareTo(p1.getPostedAt());
        });
    }

    private void updateUI() {
        dismissProgressDialog();

        Log.d(TAG, "Updating UI - Active: " + activeList.size() + ", Expired: " + expiredList.size());

        boolean hasActiveListings = !activeList.isEmpty();
        boolean hasExpiredListings = !expiredList.isEmpty();

        if (!hasActiveListings && !hasExpiredListings) {
            tvEmptyMessage.setText("You don't have any listings yet.\nTap the + button to create your first listing!");
            tvEmptyMessage.setVisibility(View.VISIBLE);

            tvActiveHeader.setVisibility(View.GONE);
            rvActiveListings.setVisibility(View.GONE);
            tvExpiredHeader.setVisibility(View.GONE);
            rvExpiredListings.setVisibility(View.GONE);
        } else {
            tvEmptyMessage.setVisibility(View.GONE);
            if (hasActiveListings) {
                tvActiveHeader.setText("Active Listings (" + activeList.size() + ")");
                tvActiveHeader.setVisibility(View.VISIBLE);
                rvActiveListings.setVisibility(View.VISIBLE);
                activeAdapter.notifyDataSetChanged();
            } else {
                tvActiveHeader.setVisibility(View.GONE);
                rvActiveListings.setVisibility(View.GONE);
            }
            if (hasExpiredListings) {
                tvExpiredHeader.setText("Inactive/Expired Listings (" + expiredList.size() + ")");
                tvExpiredHeader.setVisibility(View.VISIBLE);
                rvExpiredListings.setVisibility(View.VISIBLE);
                expiredAdapter.notifyDataSetChanged();
            } else {
                tvExpiredHeader.setVisibility(View.GONE);
                rvExpiredListings.setVisibility(View.GONE);
            }
        }
    }

    private void showProgressDialog() {
        if (progressDialog == null) {
            progressDialog = new ProgressDialog(this);
            progressDialog.setMessage("Loading your listings...");
            progressDialog.setCancelable(false);
        }

        if (!progressDialog.isShowing() && !isDestroyed) {
            progressDialog.show();
        }
    }

    private void dismissProgressDialog() {
        if (progressDialog != null && progressDialog.isShowing()) {
            progressDialog.dismiss();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);

        if (requestCode == LOCATION_PERMISSION_REQUEST_CODE) {
            locationPermissionGranted = grantResults.length > 0 &&
                    grantResults[0] == PackageManager.PERMISSION_GRANTED;

            Log.d(TAG, "Location permission granted: " + locationPermissionGranted);
        }
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        isDestroyed = true;
        dismissProgressDialog();
        if (activeList != null) activeList.clear();
        if (expiredList != null) expiredList.clear();
    }
}