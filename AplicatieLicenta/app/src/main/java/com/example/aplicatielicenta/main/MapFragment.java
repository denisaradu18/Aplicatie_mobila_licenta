package com.example.aplicatielicenta.main;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.location.Location;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentTransaction;

import com.example.aplicatielicenta.adapters.CustomInfoWindowAdapter;
import com.example.aplicatielicenta.notification.NotificationActivity;
import com.example.aplicatielicenta.models.Product;
import com.example.aplicatielicenta.product.ProductBottomSheet;
import com.example.aplicatielicenta.R;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationCallback;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationResult;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.BitmapDescriptor;
import com.google.android.gms.maps.model.BitmapDescriptorFactory;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.MapStyleOptions;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.firebase.firestore.QuerySnapshot;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

import com.google.android.material.floatingactionbutton.FloatingActionButton;

public class MapFragment extends Fragment implements OnMapReadyCallback, GoogleMap.OnCameraIdleListener {

    private static final String TAG = "MapFragment";
    private static final int LOCATION_PERMISSION_REQUEST_CODE = 1001;
    private static final int BACKGROUND_LOCATION_PERMISSION_REQUEST_CODE = 1002;
    private static final float DEFAULT_ZOOM = 16f;
    private static final double SEARCH_RADIUS_KM = 3.0;
    private static final double MIN_MOVE_DISTANCE_KM = 0.3;

    private GoogleMap mMap;
    private FirebaseFirestore db;
    private FirebaseAuth auth;
    private String currentUserId;
    private FusedLocationProviderClient fusedLocationClient;
    private LocationCallback locationCallback;
    private boolean locationPermissionGranted = false;
    private boolean backgroundLocationPermissionGranted = false;
    private Location lastKnownLocation;
    private SupportMapFragment mapFragment;
    private Map<String, String> markerImageMap = new HashMap<>();
    private boolean mapInitialized = false;
    private boolean isLoadingProducts = false;
    private Map<String, Marker> markersMap = new HashMap<>();
    private FloatingActionButton currentLocationButton;
    private LatLng lastLoadedPosition = null;

    private List<QueryDocumentSnapshot> allProducts = new ArrayList<>();
    private List<Marker> markerList = new ArrayList<>();
    private Handler debounceHandler = new Handler(Looper.getMainLooper());
    private Runnable loadProductsRunnable;

    private BitmapDescriptor foodMarkerIcon;
    private BitmapDescriptor nonFoodMarkerIcon;

    private View productCard;
    private ImageView cardImage;
    private TextView cardTitle, cardDescription;
    private Button cardButton;

    public MapFragment() {
    }

    private void getLocationPermission() {
        if (ContextCompat.checkSelfPermission(requireContext(),
                Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED) {
            locationPermissionGranted = true;

            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                if (ContextCompat.checkSelfPermission(requireContext(),
                        Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                        == PackageManager.PERMISSION_GRANTED) {
                    backgroundLocationPermissionGranted = true;
                } else {
                    requestBackgroundLocationPermission();
                }
            } else {
                backgroundLocationPermissionGranted = true;
            }
        } else {
            ActivityCompat.requestPermissions(requireActivity(),
                    new String[]{
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                    },
                    LOCATION_PERMISSION_REQUEST_CODE);
        }
    }

    private void filterMarkers(String query) {
        Log.d("FILTER", " Filtrare cu: " + query + " pe " + markerList.size() + " markeri");
        query = query.toLowerCase();

        for (Marker marker : markerList) {
            String title = marker.getTitle() != null ? marker.getTitle().toLowerCase() : "";
            String snippet = marker.getSnippet() != null ? marker.getSnippet().toLowerCase() : "";
            marker.setVisible(title.contains(query) || snippet.contains(query));
        }
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_map, container, false);

        ImageButton zoomIn = view.findViewById(R.id.zoom_in_button);
        ImageButton zoomOut = view.findViewById(R.id.zoom_out_button);

        zoomIn.setOnClickListener(v -> {
            if (mMap != null) {
                mMap.animateCamera(CameraUpdateFactory.zoomIn());
            }
        });

        zoomOut.setOnClickListener(v -> {
            if (mMap != null) {
                mMap.animateCamera(CameraUpdateFactory.zoomOut());
            }
        });

        currentLocationButton = view.findViewById(R.id.current_location_button);
        currentLocationButton.setOnClickListener(v -> getDeviceLocationFast());

        db = FirebaseFirestore.getInstance();

        auth = FirebaseAuth.getInstance();
        if (auth.getCurrentUser() != null) {
            currentUserId = auth.getCurrentUser().getUid();
        }

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(requireActivity());

        mapFragment = SupportMapFragment.newInstance();
        FragmentTransaction transaction = getChildFragmentManager().beginTransaction();
        transaction.replace(R.id.map_container, mapFragment).commit();

        EditText searchInput = view.findViewById(R.id.search_input);
        searchInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                filterMarkers(s.toString().trim().toLowerCase());
            }

            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void afterTextChanged(Editable s) {}
        });

        mapFragment.getMapAsync(this);

        productCard = view.findViewById(R.id.product_card);
        cardImage = view.findViewById(R.id.card_image);
        cardTitle = view.findViewById(R.id.card_title);
        cardDescription = view.findViewById(R.id.card_description);
        cardButton = view.findViewById(R.id.card_button);

        return view;
    }

    private void initializeMarkerIcons() {
        foodMarkerIcon = createThemedMarkerIcon(true);
        nonFoodMarkerIcon = createThemedMarkerIcon(false);
    }

    private BitmapDescriptor createThemedMarkerIcon(boolean isFood) {
        int markerSize = 140;
        int shadowOffset = 8;
        Bitmap bitmap = Bitmap.createBitmap(markerSize + shadowOffset, markerSize + shadowOffset + 40, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);

        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        int primaryColor = ContextCompat.getColor(requireContext(),
                isFood ? R.color.map_marker_food : R.color.map_marker_nonfood);
        int shadowColor = ContextCompat.getColor(requireContext(), R.color.map_marker_shadow);
        int borderColor = ContextCompat.getColor(requireContext(), R.color.map_marker_border);
        int centerColor = ContextCompat.getColor(requireContext(), R.color.map_marker_center);

        float centerX = (markerSize + shadowOffset) / 2f;
        float centerY = markerSize / 2f;
        float radius = markerSize / 2.8f;

        float teardropTop = centerY - radius * 0.8f;
        float teardropBottom = centerY + radius * 1.2f;

        paint.setColor(shadowColor);
        paint.setAlpha(100);
        canvas.drawCircle(centerX + shadowOffset, centerY + shadowOffset, radius + 4, paint);

        paint.setAlpha(60);
        drawTeardropShape(canvas, paint, centerX + shadowOffset, centerY + shadowOffset, radius + 2);

        paint.setColor(primaryColor);
        paint.setAlpha(30);
        canvas.drawCircle(centerX, centerY, radius + 15, paint);
        paint.setAlpha(50);
        canvas.drawCircle(centerX, centerY, radius + 10, paint);
        paint.setAlpha(70);
        canvas.drawCircle(centerX, centerY, radius + 6, paint);

        paint.setAlpha(255);
        paint.setColor(primaryColor);
        drawTeardropShape(canvas, paint, centerX, centerY, radius);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(4f);
        paint.setColor(borderColor);
        drawTeardropShape(canvas, paint, centerX, centerY, radius);

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.WHITE);
        paint.setAlpha(120);
        canvas.drawCircle(centerX - radius * 0.3f, centerY - radius * 0.3f, radius * 0.4f, paint);

        paint.setColor(centerColor);
        paint.setAlpha(255);
        canvas.drawCircle(centerX, centerY, radius * 0.6f, paint);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2f);
        paint.setColor(primaryColor);
        paint.setAlpha(180);
        canvas.drawCircle(centerX, centerY, radius * 0.6f, paint);

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(primaryColor);
        paint.setAlpha(255);

        if (isFood) {
            drawFoodSharingIcon(canvas, paint, centerX, centerY, radius * 0.4f);
        } else {
            drawPackageIcon(canvas, paint, centerX, centerY, radius * 0.4f);
        }

        return BitmapDescriptorFactory.fromBitmap(bitmap);
    }

    private void drawTeardropShape(Canvas canvas, Paint paint, float centerX, float centerY, float radius) {
        canvas.drawCircle(centerX, centerY, radius, paint);

        float tailHeight = radius * 0.8f;
        float tailWidth = radius * 0.4f;
        float tailTop = centerY + radius;
        float tailBottom = tailTop + tailHeight;

        android.graphics.Path tailPath = new android.graphics.Path();
        tailPath.moveTo(centerX - tailWidth / 2, tailTop);
        tailPath.lineTo(centerX + tailWidth / 2, tailTop);
        tailPath.lineTo(centerX, tailBottom);
        tailPath.close();

        canvas.drawPath(tailPath, paint);
    }

    private void drawFoodSharingIcon(Canvas canvas, Paint paint, float centerX, float centerY, float size) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(3f);
        canvas.drawCircle(centerX, centerY + size * 0.1f, size * 0.7f, paint);

        paint.setStyle(Paint.Style.FILL);
        float forkX = centerX - size * 0.5f;
        float forkY = centerY - size * 0.3f;

        canvas.drawRect(forkX - 2, forkY, forkX + 2, forkY + size * 0.8f, paint);

        canvas.drawRect(forkX - 4, forkY - size * 0.2f, forkX - 2, forkY + size * 0.1f, paint);
        canvas.drawRect(forkX, forkY - size * 0.25f, forkX + 2, forkY + size * 0.1f, paint);
        canvas.drawRect(forkX + 2, forkY - size * 0.2f, forkX + 4, forkY + size * 0.1f, paint);

        float knifeX = centerX + size * 0.5f;

        canvas.drawRect(knifeX - 2, forkY, knifeX + 2, forkY + size * 0.8f, paint);

        paint.setStrokeWidth(4f);
        paint.setStrokeCap(Paint.Cap.ROUND);
        canvas.drawLine(knifeX, forkY - size * 0.25f, knifeX, forkY + size * 0.1f, paint);
    }

    private void drawPackageIcon(Canvas canvas, Paint paint, float centerX, float centerY, float size) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(3f);

        canvas.drawRect(centerX - size * 0.6f, centerY - size * 0.4f,
                centerX + size * 0.6f, centerY + size * 0.6f, paint);

        canvas.drawLine(centerX - size * 0.6f, centerY + size * 0.1f,
                centerX + size * 0.6f, centerY + size * 0.1f, paint);
        canvas.drawLine(centerX, centerY - size * 0.4f,
                centerX, centerY + size * 0.6f, paint);

        paint.setStyle(Paint.Style.FILL);
        canvas.drawCircle(centerX - size * 0.15f, centerY - size * 0.2f, size * 0.08f, paint);
        canvas.drawCircle(centerX + size * 0.15f, centerY - size * 0.2f, size * 0.08f, paint);
        canvas.drawRect(centerX - size * 0.05f, centerY - size * 0.25f,
                centerX + size * 0.05f, centerY - size * 0.15f, paint);
    }

    private void getDeviceLocationFast() {
        if (!locationPermissionGranted || !isAdded() || getContext() == null) {
            Log.d(TAG, "Location permission not granted or fragment not attached");
            return;
        }

        try {
            if (ActivityCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_FINE_LOCATION)
                    != PackageManager.PERMISSION_GRANTED &&
                    ActivityCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_COARSE_LOCATION)
                            != PackageManager.PERMISSION_GRANTED) {
                Log.d(TAG, "Location permissions not available");
                return;
            }

            fusedLocationClient.getLastLocation()
                    .addOnSuccessListener(requireActivity(), location -> {
                        if (isAdded() && location != null) {
                            lastKnownLocation = location;
                            moveToLocation(location);
                            Log.d(TAG, "Location retrieved successfully: " + location.getLatitude() + ", " + location.getLongitude());
                        } else {
                            Log.d(TAG, "No cached location available, requesting fresh location");
                            requestSingleLocationUpdate();
                        }
                    })
                    .addOnFailureListener(e -> {
                        Log.e(TAG, "Failed to get location", e);
                        // Fallback to Bucharest coordinates
                        Location fallbackLocation = new Location("fallback");
                        fallbackLocation.setLatitude(44.4268);
                        fallbackLocation.setLongitude(26.1025);
                        moveToLocation(fallbackLocation);
                    });
        } catch (SecurityException e) {
            Log.e(TAG, "Location permission exception", e);
        } catch (Exception e) {
            Log.e(TAG, "Unexpected error getting location", e);
        }
    }

    private void requestSingleLocationUpdate() {
        if (!locationPermissionGranted || !isAdded() || getContext() == null) {
            Log.d(TAG, "Cannot request location update - permission not granted or fragment not attached");
            return;
        }

        try {
            if (ActivityCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_FINE_LOCATION)
                    != PackageManager.PERMISSION_GRANTED &&
                    ActivityCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_COARSE_LOCATION)
                            != PackageManager.PERMISSION_GRANTED) {
                Log.d(TAG, "Location permissions not available for location request");
                return;
            }

            LocationRequest locationRequest = LocationRequest.create()
                    .setPriority(LocationRequest.PRIORITY_HIGH_ACCURACY)
                    .setNumUpdates(1)
                    .setExpirationDuration(10000)
                    .setInterval(5000)
                    .setFastestInterval(2000);

            locationCallback = new LocationCallback() {
                @Override
                public void onLocationResult(@NonNull LocationResult locationResult) {
                    if (!isAdded()) {
                        Log.d(TAG, "Fragment not attached when location result received");
                        return;
                    }

                    Location location = locationResult.getLastLocation();
                    if (location != null) {
                        lastKnownLocation = location;
                        moveToLocation(location);
                        Log.d(TAG, "Fresh location retrieved: " + location.getLatitude() + ", " + location.getLongitude());
                    }

                    // Clean up location callback
                    if (fusedLocationClient != null && locationCallback != null) {
                        try {
                            fusedLocationClient.removeLocationUpdates(locationCallback);
                        } catch (SecurityException e) {
                            Log.e(TAG, "Error removing location updates", e);
                        }
                    }
                }
            };

            fusedLocationClient.requestLocationUpdates(locationRequest, locationCallback,
                    Looper.getMainLooper());

        } catch (SecurityException e) {
            Log.e(TAG, "Location update request failed - security exception", e);
        } catch (Exception e) {
            Log.e(TAG, "Location update request failed - unexpected error", e);
        }
    }

    private void moveToLocation(Location location) {
        if (mMap != null && location != null) {
            LatLng position = new LatLng(location.getLatitude(), location.getLongitude());
            mMap.animateCamera(CameraUpdateFactory.newLatLngZoom(position, DEFAULT_ZOOM), 1000, null);
        }
    }

    @Override
    public void onMapReady(@NonNull GoogleMap googleMap) {
        mMap = googleMap;
        mMap.setMapType(GoogleMap.MAP_TYPE_NORMAL);

        try {
            boolean success = mMap.setMapStyle(
                    MapStyleOptions.loadRawResourceStyle(requireContext(), R.raw.map_dark_style));
            if (!success) {
                Log.e(TAG, "Map style application failed");
            }
        } catch (Resources.NotFoundException e) {
            Log.e(TAG, "Could not load map style", e);
        }

        initializeMarkerIcons();

        mMap.setInfoWindowAdapter(new CustomInfoWindowAdapter(requireContext(), markerImageMap));
        mMap.setOnCameraIdleListener(this);

        mMap.getUiSettings().setMapToolbarEnabled(false);
        mMap.getUiSettings().setIndoorLevelPickerEnabled(false);
        mMap.getUiSettings().setCompassEnabled(false);

        getLocationPermission();
        updateLocationUI();

        getDeviceLocationFast();

        if (!mapInitialized) {
            mapInitialized = true;
            new Handler(Looper.getMainLooper()).postDelayed(() -> {
                if (isAdded() && mMap != null) {
                    loadInitialProducts();
                }
            }, 100);
        }

        mMap.setOnMarkerClickListener(marker -> {
            String productId = (String) marker.getTag();
            if (productId != null) {
                showProductBottomSheet(productId);
            }
            return true;
        });

        mMap.setOnMapClickListener(latLng -> {
            if (productCard.getVisibility() == View.VISIBLE) {
                productCard.setVisibility(View.GONE);
            }
        });
    }

    @Override
    public void onCameraIdle() {
        if (loadProductsRunnable != null) {
            debounceHandler.removeCallbacks(loadProductsRunnable);
        }

        loadProductsRunnable = () -> {
            if (mMap != null && isAdded()) {
                LatLng center = mMap.getCameraPosition().target;
                loadProductsNear(center.latitude, center.longitude, SEARCH_RADIUS_KM);
            }
        };

        debounceHandler.postDelayed(loadProductsRunnable, 500);
    }

    private void loadProductsNear(double lat, double lng, double radiusKm) {
        if (isLoadingProducts || allProducts.isEmpty()) return;

        if (lastLoadedPosition != null) {
            float[] results = new float[1];
            Location.distanceBetween(
                    lastLoadedPosition.latitude, lastLoadedPosition.longitude,
                    lat, lng, results);
            float distanceInMeters = results[0];

            if (distanceInMeters < MIN_MOVE_DISTANCE_KM * 1000) {
                return;
            }
        }

        lastLoadedPosition = new LatLng(lat, lng);
        isLoadingProducts = true;

        CompletableFuture.supplyAsync(() -> {
            Set<String> visibleProductIds = new HashSet<>();
            Map<String, ProductMarkerData> newMarkers = new HashMap<>();

            int processedCount = 0;
            int maxProducts = Math.min(200, allProducts.size());

            for (QueryDocumentSnapshot document : allProducts) {
                if (processedCount >= maxProducts) break;

                String productId = document.getId();
                Double productLat = document.getDouble("latitude");
                Double productLng = document.getDouble("longitude");

                if (productLat != null && productLng != null) {
                    double latDiff = Math.abs(lat - productLat);
                    double lngDiff = Math.abs(lng - productLng);

                    if (latDiff > 0.05 || lngDiff > 0.05) {
                        processedCount++;
                        continue;
                    }

                    if (shouldHideProduct(document)) {
                        processedCount++;
                        continue;
                    }

                    float[] results = new float[1];
                    Location.distanceBetween(lat, lng, productLat, productLng, results);
                    float distanceInMeters = results[0];

                    if (distanceInMeters <= radiusKm * 1000) {
                        visibleProductIds.add(productId);

                        if (!markersMap.containsKey(productId)) {
                            ProductMarkerData markerData = new ProductMarkerData(
                                    productId,
                                    new LatLng(productLat, productLng),
                                    document.getString("title"),
                                    document.getString("description"),
                                    document.getString("categoryType"),
                                    getFirstImageUrl(document)
                            );
                            newMarkers.put(productId, markerData);
                        }
                    }
                }
                processedCount++;
            }

            return new MarkerUpdateData(visibleProductIds, newMarkers);
        }).thenAcceptAsync(updateData -> {
            updateMarkersOnMap(updateData);
            isLoadingProducts = false;
        }, ContextCompat.getMainExecutor(requireContext()));
    }

    private void loadInitialProducts() {
        if (isLoadingProducts) return;

        CompletableFuture.supplyAsync(() -> {
            try {
                return loadProductsFromFirestoreSync();
            } catch (Exception e) {
                Log.e(TAG, "Error loading initial products", e);
                return new ArrayList<QueryDocumentSnapshot>();
            }
        }).thenAcceptAsync(products -> {
            allProducts.clear();
            allProducts.addAll(products);

            if (mMap != null && isAdded()) {
                LatLng center = mMap.getCameraPosition().target;
                loadProductsNear(center.latitude, center.longitude, SEARCH_RADIUS_KM);
            }
        }, ContextCompat.getMainExecutor(requireContext()));
    }

    private List<QueryDocumentSnapshot> loadProductsFromFirestoreSync() {
        CompletableFuture<List<QueryDocumentSnapshot>> future = new CompletableFuture<>();

        db.collection("products")
                .whereEqualTo("available", true)
                .limit(100)
                .get()
                .addOnSuccessListener(querySnapshot -> {
                    Log.d(TAG, "Query with 'available' field returned " + querySnapshot.size() + " products");

                    if (querySnapshot.isEmpty()) {
                        loadProductsWithAlternativeField(future);
                    } else {
                        List<QueryDocumentSnapshot> availableProducts = new ArrayList<>();
                        for (QueryDocumentSnapshot doc : querySnapshot) {
                            String productUserId = doc.getString("userId");

                            if (productUserId != null &&
                                    !productUserId.equals(currentUserId) &&
                                    doc.getDouble("latitude") != null &&
                                    doc.getDouble("longitude") != null &&
                                    !shouldHideProduct(doc)) {
                                availableProducts.add(doc);
                            }
                        }
                        future.complete(availableProducts);
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error loading products with 'available' field", e);
                    loadProductsWithAlternativeField(future);
                });

        try {
            return future.get(8, TimeUnit.SECONDS);
        } catch (Exception e) {
            Log.e(TAG, "Timeout loading products (8s)", e);
            return new ArrayList<>();
        }
    }

    private boolean shouldHideProduct(QueryDocumentSnapshot document) {
        try {
            Product product = document.toObject(Product.class);
            if (product == null) {
                return true;
            }
            boolean isAvailable = product.isAvailable();

            if (!isAvailable) {
                String productId = document.getId();
                String title = document.getString("title");
                String reason = "";

                if (!Boolean.TRUE.equals(product.getIsAvailable())) {
                    reason = "marked as unavailable";
                } else if (product.isExpired()) {
                    reason = "expired";
                } else if (product.isListingExpired()) {
                    reason = "listing expired";
                }

                Log.d(TAG, "Hiding product '" + title + "' (ID: " + productId + ") - " + reason);
                return true;
            }

            return false;
        } catch (Exception e) {
            Log.e(TAG, "Error converting document to Product", e);
            return true;
        }
    }


    private void loadProductsWithAlternativeField(CompletableFuture<List<QueryDocumentSnapshot>> future) {
        db.collection("products")
                .whereEqualTo("isAvailable", true)
                .limit(80)
                .get()
                .addOnSuccessListener(querySnapshot -> {
                    Log.d(TAG, "Query with 'isAvailable' field returned " + querySnapshot.size() + " products");

                    if (querySnapshot.isEmpty()) {
                        loadAllProductsAndFilterMap(future);
                    } else {
                        List<QueryDocumentSnapshot> availableProducts = new ArrayList<>();
                        for (QueryDocumentSnapshot doc : querySnapshot) {
                            String productUserId = doc.getString("userId");
                            if (productUserId != null &&
                                    !productUserId.equals(currentUserId) &&
                                    doc.getDouble("latitude") != null &&
                                    doc.getDouble("longitude") != null &&
                                    !shouldHideProduct(doc)) {
                                availableProducts.add(doc);
                            }
                        }
                        future.complete(availableProducts);
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error loading products with 'isAvailable' field", e);
                    loadAllProductsAndFilterMap(future);
                });
    }

    private void loadAllProductsAndFilterMap(CompletableFuture<List<QueryDocumentSnapshot>> future) {
        db.collection("products")
                .limit(100)
                .get()
                .addOnSuccessListener(querySnapshot -> {
                    Log.d(TAG, "Loaded " + querySnapshot.size() + " products for filtering");

                    List<QueryDocumentSnapshot> availableProducts = new ArrayList<>();
                    for (QueryDocumentSnapshot doc : querySnapshot) {
                        String productUserId = doc.getString("userId");

                        Boolean isAvailable = doc.getBoolean("available");
                        if (isAvailable == null) {
                            isAvailable = doc.getBoolean("isAvailable");
                        }

                        if (productUserId != null &&
                                !productUserId.equals(currentUserId) &&
                                doc.getDouble("latitude") != null &&
                                doc.getDouble("longitude") != null &&
                                (isAvailable == null || isAvailable) &&
                                !shouldHideProduct(doc)) {
                            availableProducts.add(doc);
                        }
                    }
                    future.complete(availableProducts);
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error loading all products", e);
                    future.completeExceptionally(e);
                });
    }

    private void updateMarkersOnMap(MarkerUpdateData updateData) {
        if (mMap == null) return;
        for (ProductMarkerData markerData : updateData.newMarkers.values()) {
            MarkerOptions markerOptions = new MarkerOptions()
                    .position(markerData.position)
                    .title(markerData.title != null ? markerData.title : "No title")
                    .snippet(markerData.description != null ? markerData.description : "No description")
                    .anchor(0.5f, 0.9f);

            BitmapDescriptor markerIcon = "Food".equals(markerData.categoryType)
                    ? foodMarkerIcon : nonFoodMarkerIcon;
            markerOptions.icon(markerIcon);

            Marker marker = mMap.addMarker(markerOptions);
            if (marker != null) {
                marker.setTag(markerData.productId);
                markerList.add(marker);
                markersMap.put(markerData.productId, marker);
                markerImageMap.put(marker.getId(), markerData.imageUrl);

                animateMarkerEntrance(marker);
            }
        }

        for (Map.Entry<String, Marker> entry : markersMap.entrySet()) {
            String productId = entry.getKey();
            Marker marker = entry.getValue();
            boolean shouldBeVisible = updateData.visibleProductIds.contains(productId);

            if (marker.isVisible() != shouldBeVisible) {
                marker.setVisible(shouldBeVisible);
                if (shouldBeVisible) {
                    animateMarkerEntrance(marker);
                }
            }
        }

        applySearchFilter();
    }

    private void animateMarkerEntrance(Marker marker) {
        new Handler(Looper.getMainLooper()).post(() -> {
            if (marker != null) {
                marker.setAlpha(0.0f);

                animateMarkerAlpha(marker, 0.0f, 1.0f, 0, 150);
                animateMarkerAlpha(marker, 1.0f, 0.8f, 150, 100);
                animateMarkerAlpha(marker, 0.8f, 1.0f, 250, 100);
                animateMarkerAlpha(marker, 1.0f, 0.9f, 350, 80);
                animateMarkerAlpha(marker, 0.9f, 1.0f, 430, 70);
            }
        });
    }

    private void animateMarkerAlpha(Marker marker, float fromAlpha, float toAlpha, int delay, int duration) {
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            if (marker != null) {
                animateAlphaChange(marker, fromAlpha, toAlpha, duration);
            }
        }, delay);
    }

    private void animateAlphaChange(Marker marker, float fromAlpha, float toAlpha, int duration) {
        int steps = 10;
        float alphaStep = (toAlpha - fromAlpha) / steps;
        int stepDuration = duration / steps;

        for (int i = 0; i <= steps; i++) {
            final float currentAlpha = fromAlpha + (alphaStep * i);
            new Handler(Looper.getMainLooper()).postDelayed(() -> {
                if (marker != null) {
                    marker.setAlpha(Math.max(0.0f, Math.min(1.0f, currentAlpha)));
                }
            }, stepDuration * i);
        }
    }

    private void applySearchFilter() {
        View view = getView();
        if (view != null) {
            EditText searchInput = view.findViewById(R.id.search_input);
            String query = searchInput.getText().toString().trim().toLowerCase();
            if (!query.isEmpty()) {
                filterMarkers(query);
            }
        }
    }

    private String getFirstImageUrl(QueryDocumentSnapshot document) {
        List<String> imageUrls = (List<String>) document.get("imageUrls");
        return (imageUrls != null && !imageUrls.isEmpty()) ? imageUrls.get(0) : "";
    }

    private void showProductBottomSheet(String productId) {
        db.collection("products").document(productId).get()
                .addOnSuccessListener(document -> {
                    if (document.exists()) {
                        String title = document.getString("title");
                        String description = document.getString("description");
                        List<String> imageUrls = (List<String>) document.get("imageUrls");

                        ProductBottomSheet bottomSheet = new ProductBottomSheet(
                                productId, title, description, imageUrls);
                        bottomSheet.show(getChildFragmentManager(), bottomSheet.getTag());
                    }
                });
    }

    private void requestBackgroundLocationPermission() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            if (ContextCompat.checkSelfPermission(requireContext(),
                    Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                    != PackageManager.PERMISSION_GRANTED) {

                new AlertDialog.Builder(requireContext())
                        .setTitle("Background Location Permission")
                        .setMessage("This app needs background location access to show nearby products when the app is in the background. Please select 'Allow all the time' in the next screen.")
                        .setPositiveButton("OK", (dialog, which) -> {
                            ActivityCompat.requestPermissions(requireActivity(),
                                    new String[]{Manifest.permission.ACCESS_BACKGROUND_LOCATION},
                                    BACKGROUND_LOCATION_PERMISSION_REQUEST_CODE);
                        })
                        .setNegativeButton("Skip", (dialog, which) -> {
                            Log.d(TAG, "Background location permission skipped");
                        })
                        .show();
            }
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode,
                                           @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        locationPermissionGranted = false;
        backgroundLocationPermissionGranted = false;
        if (requestCode == LOCATION_PERMISSION_REQUEST_CODE) {
            if (grantResults.length > 0
                    && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                locationPermissionGranted = true;
            }
        } else if (requestCode == BACKGROUND_LOCATION_PERMISSION_REQUEST_CODE) {
            if (grantResults.length > 0
                    && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                backgroundLocationPermissionGranted = true;
            }
        }
        updateLocationUI();
    }

    private void updateLocationUI() {
        if (mMap == null || !isAdded() || getContext() == null) {
            Log.d(TAG, "Cannot update location UI - map not ready or fragment not attached");
            return;
        }

        try {
            if (locationPermissionGranted) {
                if (ActivityCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_FINE_LOCATION)
                        == PackageManager.PERMISSION_GRANTED ||
                        ActivityCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_COARSE_LOCATION)
                                == PackageManager.PERMISSION_GRANTED) {

                    mMap.setMyLocationEnabled(true);
                    mMap.getUiSettings().setMyLocationButtonEnabled(false);
                    Log.d(TAG, "Location UI enabled successfully");
                } else {
                    Log.d(TAG, "Location permissions revoked, disabling location UI");
                    locationPermissionGranted = false;
                    mMap.setMyLocationEnabled(false);
                    mMap.getUiSettings().setMyLocationButtonEnabled(false);
                }
            } else {
                Log.d(TAG, "Location permission not granted, disabling location UI");
                mMap.setMyLocationEnabled(false);
                mMap.getUiSettings().setMyLocationButtonEnabled(false);
                lastKnownLocation = null;

            }
        } catch (SecurityException e) {
            Log.e(TAG, "Security exception in updateLocationUI", e);
            try {
                mMap.setMyLocationEnabled(false);
                mMap.getUiSettings().setMyLocationButtonEnabled(false);
            } catch (Exception ex) {
                Log.e(TAG, "Failed to disable location UI", ex);
            }
        } catch (Exception e) {
            Log.e(TAG, "Unexpected error in updateLocationUI", e);
        }
    }

    @Override
    public void onPause() {
        super.onPause();
        Log.d(TAG, "Fragment paused, cleaning up location updates");
        if (fusedLocationClient != null && locationCallback != null) {
            try {
                fusedLocationClient.removeLocationUpdates(locationCallback);
                Log.d(TAG, "Location updates removed successfully");
            } catch (SecurityException e) {
                Log.e(TAG, "Security exception removing location updates", e);
            } catch (Exception e) {
                Log.e(TAG, "Error removing location updates", e);
            }
        }

        if (debounceHandler != null && loadProductsRunnable != null) {
            debounceHandler.removeCallbacks(loadProductsRunnable);
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        Log.d(TAG, "Fragment resumed, refreshing map to remove expired products");

        if (mMap != null && mapInitialized) {
            new Handler(Looper.getMainLooper()).postDelayed(() -> {
                if (isAdded() && mMap != null) {
                    refreshMap();
                }
            }, 500);
        }
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        Log.d(TAG, "Fragment destroyed, performing final cleanup");

        try {
            if (fusedLocationClient != null && locationCallback != null) {
                fusedLocationClient.removeLocationUpdates(locationCallback);
            }
            locationCallback = null;
            fusedLocationClient = null;

            if (debounceHandler != null && loadProductsRunnable != null) {
                debounceHandler.removeCallbacks(loadProductsRunnable);
            }
            loadProductsRunnable = null;
            debounceHandler = null;

            if (markersMap != null) {
                markersMap.clear();
                markersMap = null;
            }
            if (markerImageMap != null) {
                markerImageMap.clear();
                markerImageMap = null;
            }
            if (markerList != null) {
                markerList.clear();
                markerList = null;
            }
            if (allProducts != null) {
                allProducts.clear();
                allProducts = null;
            }

            mMap = null;
            lastKnownLocation = null;

            Log.d(TAG, "Fragment cleanup completed successfully");

        } catch (Exception e) {
            Log.e(TAG, "Error during fragment cleanup", e);
        }
    }

    public void refreshMap() {
        if (mMap != null) {
            mMap.clear();
            markersMap.clear();
            markerImageMap.clear();
            markerList.clear();

            allProducts.clear();
            lastLoadedPosition = null;

            loadInitialProducts();

            Log.d(TAG, "Map refreshed - all markers cleared and products reloaded");
        }
    }

    private static class ProductMarkerData {
        final String productId;
        final LatLng position;
        final String title;
        final String description;
        final String categoryType;
        final String imageUrl;

        ProductMarkerData(String productId, LatLng position, String title,
                          String description, String categoryType, String imageUrl) {
            this.productId = productId;
            this.position = position;
            this.title = title;
            this.description = description;
            this.categoryType = categoryType;
            this.imageUrl = imageUrl;
        }
    }

    private static class MarkerUpdateData {
        final Set<String> visibleProductIds;
        final Map<String, ProductMarkerData> newMarkers;

        MarkerUpdateData(Set<String> visibleProductIds, Map<String, ProductMarkerData> newMarkers) {
            this.visibleProductIds = visibleProductIds;
            this.newMarkers = newMarkers;
        }
    }
}
