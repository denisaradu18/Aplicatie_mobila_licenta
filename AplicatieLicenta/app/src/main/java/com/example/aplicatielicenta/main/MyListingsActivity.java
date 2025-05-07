package com.example.aplicatielicenta.main;

import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.gms.tasks.CancellationToken;
import com.google.android.gms.tasks.OnTokenCanceledListener;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.app.ActivityCompat;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.aplicatielicenta.R;
import com.example.aplicatielicenta.adapters.ProductAdapter;
import com.example.aplicatielicenta.models.Product;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

public class MyListingsActivity extends AppCompatActivity {

    private RecyclerView rvActiveListings, rvInactiveListings;
    private ProductAdapter activeAdapter, inactiveAdapter;
    private List<Product> activeList = new ArrayList<>();
    private List<Product> inactiveList = new ArrayList<>();
    private FirebaseFirestore db;
    private String userId;
    private TextView tvEmptyMessage;
    private FusedLocationProviderClient fusedLocationProviderClient;
    private double userLatitude = 0.0;
    private double userLongitude = 0.0;
    private Executor executor = Executors.newSingleThreadExecutor();
    private Handler mainHandler = new Handler(Looper.getMainLooper());
    private boolean isDataLoaded = false;
    private boolean isLocationRequested = false;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_my_listings);
        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);

        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayShowTitleEnabled(false);
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setHomeButtonEnabled(true);
        }

        TextView toolbarTitle = findViewById(R.id.toolbar_title);
        if (toolbarTitle != null) {
            toolbarTitle.setText("My Listings");
        }

        try {
            if (getSupportActionBar() != null) {
                getSupportActionBar().setTitle("My Listings");
                getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            }

            // Afișarea unui mesaj de încărcare
            tvEmptyMessage = findViewById(R.id.tv_empty_message);
            tvEmptyMessage.setText("Loading your listings...");
            tvEmptyMessage.setVisibility(View.VISIBLE);

            // Inițializarea RecyclerView-urilor
            setupRecyclerViews();

            // Inițializarea bazei de date
            db = FirebaseFirestore.getInstance();

            // Verificarea și obținerea ID-ului utilizatorului
            if (FirebaseAuth.getInstance().getCurrentUser() != null) {
                userId = FirebaseAuth.getInstance().getCurrentUser().getUid();

                // Inițializarea clientului pentru locație
                fusedLocationProviderClient = LocationServices.getFusedLocationProviderClient(this);

                // Încercarea de a obține locația (cu timeout)
                requestLocationWithTimeout();
            } else {
                tvEmptyMessage.setText("Please sign in to view your listings.");
                tvEmptyMessage.setVisibility(View.VISIBLE);
            }
        } catch (Exception e) {
            Toast.makeText(this, "An error occurred. Please try again.", Toast.LENGTH_SHORT).show();
            finish();
        }
    }

    private void setupRecyclerViews() {
        // Inițializarea vederilor
        rvActiveListings = findViewById(R.id.rv_active_listings);
        rvInactiveListings = findViewById(R.id.rv_inactive_listings);

        // Configurarea RecyclerView-urilor cu LayoutManagers
        rvActiveListings.setLayoutManager(new GridLayoutManager(this, 2));
        rvInactiveListings.setLayoutManager(new GridLayoutManager(this, 2));

        // Utilizarea thread safe lists
        List<Product> safeActiveList = Collections.synchronizedList(activeList);
        List<Product> safeInactiveList = Collections.synchronizedList(inactiveList);

        // Crearea adaptorilor inițiali
        activeAdapter = new ProductAdapter(safeActiveList, 0, 0);
        inactiveAdapter = new ProductAdapter(safeInactiveList, 0, 0, true);

        // Setarea adaptorilor
        rvActiveListings.setAdapter(activeAdapter);
        rvInactiveListings.setAdapter(inactiveAdapter);
    }

    private void requestLocationWithTimeout() {
        if (isLocationRequested) {
            return; // Evităm solicitări multiple
        }

        isLocationRequested = true;

        // Setăm un timeout pentru a nu bloca utilizatorul
        mainHandler.postDelayed(() -> {
            if (!isDataLoaded) {
                // Dacă datele nu au fost încărcate după 1 secundă, le încărcăm fără locație
                loadUserListings();
            }
        }, 1000);

        // Încercăm să obținem locația în background
        executor.execute(() -> {
            try {
                if (ActivityCompat.checkSelfPermission(this, android.Manifest.permission.ACCESS_FINE_LOCATION) ==
                        PackageManager.PERMISSION_GRANTED) {

                    // Folosim getCurrentLocation în loc de getLastLocation
                    // pentru un răspuns mai rapid și mai fiabil
                    fusedLocationProviderClient.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY,
                                    new CancellationToken() {
                                        @Override
                                        public boolean isCancellationRequested() {
                                            return false;
                                        }

                                        @Override
                                        public CancellationToken onCanceledRequested(OnTokenCanceledListener onTokenCanceledListener) {
                                            return this;
                                        }
                                    })
                            .addOnSuccessListener(location -> {
                                if (location != null) {
                                    userLatitude = location.getLatitude();
                                    userLongitude = location.getLongitude();
                                }

                                if (!isDataLoaded) {
                                    isDataLoaded = true;
                                    mainHandler.post(() -> {
                                        // Actualizăm adapterii pe thread-ul principal
                                        updateAdaptersWithLocation();
                                        loadUserListings();
                                    });
                                }
                            })
                            .addOnFailureListener(e -> {
                                if (!isDataLoaded) {
                                    isDataLoaded = true;
                                    mainHandler.post(this::loadUserListings);
                                }
                            });
                } else {
                    if (!isDataLoaded) {
                        isDataLoaded = true;
                        mainHandler.post(this::loadUserListings);
                    }
                }
            } catch (Exception e) {
                if (!isDataLoaded) {
                    isDataLoaded = true;
                    mainHandler.post(this::loadUserListings);
                }
            }
        });
    }

    private void updateAdaptersWithLocation() {
        try {
            // Actualizăm adapterii cu locația curentă
            activeAdapter = new ProductAdapter(activeList, userLatitude, userLongitude);
            inactiveAdapter = new ProductAdapter(inactiveList, userLatitude, userLongitude, true);

            // Setăm adapterii în RecyclerViews
            rvActiveListings.setAdapter(activeAdapter);
            rvInactiveListings.setAdapter(inactiveAdapter);
        } catch (Exception e) {
            // Dacă apare o eroare, folosim adapterii existenți
        }
    }

    private void loadUserListings() {
        try {
            // Afișăm un indicator de încărcare
            tvEmptyMessage.setText("Loading your listings...");
            tvEmptyMessage.setVisibility(View.VISIBLE);

            // Golim listele pentru a evita duplicatele
            activeList.clear();
            inactiveList.clear();

            // Notificăm adaptoarele de schimbare
            activeAdapter.notifyDataSetChanged();
            inactiveAdapter.notifyDataSetChanged();

            // Creăm o listă temporară pentru toate produsele
            List<Product> allProducts = new ArrayList<>();

            // Limităm numărul de rezultate pentru performanță îmbunătățită
            db.collection("products")
                    .whereEqualTo("userId", userId)
                    .limit(50) // Limitare pentru performanță
                    .get()
                    .addOnSuccessListener(querySnapshots -> {
                        try {
                            // Prima etapă: colectăm toate produsele
                            for (QueryDocumentSnapshot doc : querySnapshots) {
                                try {
                                    Product product = doc.toObject(Product.class);
                                    if (product != null) {
                                        allProducts.add(product);
                                    }
                                } catch (Exception e) {
                                    Log.e("MyListingsActivity", "Eroare la procesarea unui produs: " + e.getMessage());
                                    // Ignorăm produsele cu erori
                                }
                            }

                            // Dacă nu avem produse, afișăm un mesaj
                            if (allProducts.isEmpty()) {
                                mainHandler.post(() -> {
                                    tvEmptyMessage.setText("You don't have any listings yet.");
                                    tvEmptyMessage.setVisibility(View.VISIBLE);
                                });
                                return;
                            }

                            // Folosim un contor pentru a ști când am terminat de verificat toate produsele
                            final int[] processedCount = {0};
                            final int totalCount = allProducts.size();

                            // A doua etapă: verificăm tranzacțiile pentru fiecare produs
                            for (Product product : allProducts) {
                                String productId = product.getId();
                                if (productId != null && !productId.isEmpty()) {
                                    db.collection("transactions")
                                            .whereEqualTo("productId", productId)
                                            .whereIn("status", Arrays.asList("accepted", "pending", "completed"))
                                            .limit(1)  // Avem nevoie doar să știm dacă există
                                            .get()
                                            .addOnSuccessListener(transactionQuery -> {
                                                try {
                                                    boolean hasActiveTransaction = !transactionQuery.isEmpty();

                                                    // Disponibilitatea finală depinde atât de isAvailable() cât și de absența tranzacțiilor active
                                                    boolean finalAvailability = product.isAvailable() && !hasActiveTransaction;

                                                    // Plasăm în lista corectă bazată pe disponibilitatea reală
                                                    synchronized (this) {
                                                        if (finalAvailability) {
                                                            activeList.add(product);
                                                        } else {
                                                            inactiveList.add(product);
                                                        }
                                                    }

                                                    // Incrementăm contorul de produse procesate
                                                    processedCount[0]++;

                                                    // Dacă am procesat toate produsele, actualizăm UI-ul
                                                    if (processedCount[0] >= totalCount) {
                                                        mainHandler.post(() -> {
                                                            try {
                                                                // Actualizăm adaptoarele pe thread-ul principal
                                                                activeAdapter.notifyDataSetChanged();
                                                                inactiveAdapter.notifyDataSetChanged();
                                                                checkEmptyState();
                                                            } catch (Exception e) {
                                                                Log.e("MyListingsActivity", "Eroare la actualizarea UI: " + e.getMessage());
                                                                tvEmptyMessage.setText("Error displaying listings.");
                                                                tvEmptyMessage.setVisibility(View.VISIBLE);
                                                            }
                                                        });
                                                    }
                                                } catch (Exception e) {
                                                    Log.e("MyListingsActivity", "Eroare la procesarea rezultatului tranzacției: " + e.getMessage());
                                                    processError();
                                                }
                                            })
                                            .addOnFailureListener(e -> {
                                                Log.e("MyListingsActivity", "Eroare la obținerea tranzacțiilor: " + e.getMessage());
                                                processedCount[0]++;

                                                // Dacă eșuăm la obținerea tranzacțiilor, folosim doar isAvailable()
                                                synchronized (this) {
                                                    if (product.isAvailable()) {
                                                        activeList.add(product);
                                                    } else {
                                                        inactiveList.add(product);
                                                    }
                                                }

                                                // Verificăm dacă am terminat de procesat toate produsele
                                                if (processedCount[0] >= totalCount) {
                                                    processAllCompleted();
                                                }
                                            });
                                } else {
                                    // Pentru produsele fără ID, incrementăm contorul
                                    processedCount[0]++;
                                    if (processedCount[0] >= totalCount) {
                                        processAllCompleted();
                                    }
                                }
                            }
                        } catch (Exception e) {
                            Log.e("MyListingsActivity", "Eroare la procesarea listei de produse: " + e.getMessage());
                            mainHandler.post(() -> {
                                tvEmptyMessage.setText("Error processing listings.");
                                tvEmptyMessage.setVisibility(View.VISIBLE);
                            });
                        }
                    })
                    .addOnFailureListener(e -> {
                        Log.e("MyListingsActivity", "Eroare la obținerea produselor: " + e.getMessage());
                        mainHandler.post(() -> {
                            tvEmptyMessage.setText("Error loading listings.");
                            tvEmptyMessage.setVisibility(View.VISIBLE);
                        });
                    });
        } catch (Exception e) {
            Log.e("MyListingsActivity", "Eroare generală în loadUserListings: " + e.getMessage());
            mainHandler.post(() -> {
                tvEmptyMessage.setText("Error loading listings.");
                tvEmptyMessage.setVisibility(View.VISIBLE);
            });
        }
    }

    // Metode helper pentru a reduce duplicarea codului
    private void processAllCompleted() {
        mainHandler.post(() -> {
            try {
                activeAdapter.notifyDataSetChanged();
                inactiveAdapter.notifyDataSetChanged();
                checkEmptyState();
            } catch (Exception e) {
                Log.e("MyListingsActivity", "Eroare la actualizarea UI după finalizare: " + e.getMessage());
                tvEmptyMessage.setText("Error displaying listings.");
                tvEmptyMessage.setVisibility(View.VISIBLE);
            }
        });
    }


    private void processError() {
        mainHandler.post(() -> {
            try {
                if (activeList.isEmpty() && inactiveList.isEmpty()) {
                    tvEmptyMessage.setText("Error loading listings data.");
                    tvEmptyMessage.setVisibility(View.VISIBLE);
                }
            } catch (Exception e) {
                Log.e("MyListingsActivity", "Eroare la procesarea erorii: " + e.getMessage());
            }
        });
    }
    private void checkEmptyState() {
        if (activeList.isEmpty() && inactiveList.isEmpty()) {
            tvEmptyMessage.setText("You don't have any listings yet.");
            tvEmptyMessage.setVisibility(View.VISIBLE);
        } else {
            tvEmptyMessage.setVisibility(View.GONE);
        }
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }
}