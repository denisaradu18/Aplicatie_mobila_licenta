package com.example.aplicatielicenta.main;

import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import android.Manifest;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.app.ActivityCompat;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.aplicatielicenta.GridSpacingItemDecoration;

import com.example.aplicatielicenta.R;
import com.example.aplicatielicenta.adapters.ProductAdapter;
import com.example.aplicatielicenta.models.Product;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.List;
import java.util.HashSet;
import java.util.Set;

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

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_favorites);

        setupToolbar();

        recyclerView = findViewById(R.id.recycler_view);
        tvEmptyMessage = findViewById(R.id.tv_empty_message);

        db = FirebaseFirestore.getInstance();
        userId = FirebaseAuth.getInstance().getCurrentUser().getUid();
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);

        // Obținem locația utilizatorului
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            fusedLocationClient.getLastLocation()
                    .addOnSuccessListener(location -> {
                        if (location != null) {
                            userLatitude = location.getLatitude();
                            userLongitude = location.getLongitude();
                        }
                        setupRecyclerView(); // Configurăm RecyclerView după ce avem locația
                    });
        } else {
            // Dacă nu avem permisiune, folosim coordonate default
            setupRecyclerView();
        }
    }

    private void setupRecyclerView() {
        recyclerView.setLayoutManager(new GridLayoutManager(this, 2));
        recyclerView.addItemDecoration(new GridSpacingItemDecoration(16));

        productList = new ArrayList<>();
        productAdapter = new ProductAdapter(productList, userLatitude, userLongitude);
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

                    // Folosim Set pentru a elimina duplicate eficient
                    Set<String> productIds = new HashSet<>();
                    List<String> expiredFavoriteIds = new ArrayList<>();

                    // Pas 1: Colectăm toate ID-urile de produse unice din favorite
                    for (QueryDocumentSnapshot doc : queryDocumentSnapshots) {
                        String favoriteId = doc.getId();
                        String productId = doc.getString("productId");

                        if (productId != null) {
                            // Adăugam ID-ul produsului în set (automat elimină duplicate)
                            productIds.add(productId);
                        }
                    }

                    // Dacă nu am găsit produse valide
                    if (productIds.isEmpty()) {
                        tvEmptyMessage.setVisibility(View.VISIBLE);
                        recyclerView.setVisibility(View.GONE);
                        return;
                    }

                    // Lista temporară pentru a colecta toate produsele înainte de afișare
                    List<Product> tempProductList = new ArrayList<>();
                    final int[] productsToLoad = {productIds.size()};
                    final int[] productsLoaded = {0};

                    // Pas 2: Încărcăm detaliile pentru fiecare produs
                    for (String productId : productIds) {
                        db.collection("products").document(productId)
                                .get()
                                .addOnSuccessListener(productSnapshot -> {
                                    productsLoaded[0]++;

                                    if (productSnapshot.exists()) {
                                        Product product = productSnapshot.toObject(Product.class);
                                        if (product != null) {
                                            // Adăugăm produsul în lista temporară
                                            tempProductList.add(product);
                                        }
                                    } else {
                                        // Produsul nu mai există, marcăm favoritul pentru ștergere
                                        deleteExpiredFavorite(productId);
                                    }

                                    // Verificăm dacă am terminat de încărcat toate produsele
                                    if (productsLoaded[0] == productsToLoad[0]) {
                                        // Actualizăm UI-ul o singură dată, la final
                                        updateUI(tempProductList);
                                    }
                                })
                                .addOnFailureListener(e -> {
                                    productsLoaded[0]++;

                                    // Verificăm dacă am terminat încărcarea produselor, chiar dacă a eșuat
                                    if (productsLoaded[0] == productsToLoad[0]) {
                                        updateUI(tempProductList);
                                    }
                                });
                    }
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(FavoritesActivity.this, "Eroare la încărcarea favoritelor.", Toast.LENGTH_SHORT).show();
                    tvEmptyMessage.setVisibility(View.VISIBLE);
                    recyclerView.setVisibility(View.GONE);
                });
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
            productAdapter.notifyDataSetChanged(); // Notificăm o singură dată
        }
    }

    private void deleteExpiredFavorite(String productId) {
        // Ștergem toate favoritele pentru acest produs expirat
        db.collection("favorites")
                .whereEqualTo("userId", userId)
                .whereEqualTo("productId", productId)
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    for (QueryDocumentSnapshot doc : queryDocumentSnapshots) {
                        db.collection("favorites").document(doc.getId()).delete();
                    }
                });
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }
}