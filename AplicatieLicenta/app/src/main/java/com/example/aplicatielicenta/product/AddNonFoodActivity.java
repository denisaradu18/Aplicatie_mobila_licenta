package com.example.aplicatielicenta.product;

import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.util.Log;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Spinner;
import android.widget.Toast;
import android.Manifest;

import com.example.aplicatielicenta.R;
import com.example.aplicatielicenta.adapters.ImageAdapter;
import com.example.aplicatielicenta.models.BadgeManager;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.aplicatielicenta.databinding.ActivityAddNonFoodBinding;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.firebase.firestore.FirebaseFirestore;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class AddNonFoodActivity extends AppCompatActivity implements OnMapReadyCallback {

    private GoogleMap mMap;
    private LatLng selectedLocation;
    protected ActivityAddNonFoodBinding binding;

    private static final int REQUEST_LOCATION_PERMISSION = 1001;
    private static final int REQUEST_IMAGE_CAPTURE = 1;
    private static final int REQUEST_PICK_IMAGE = 2;
    private static final int REQUEST_LOCATION_PICKER = 3;

    protected LatLng selectedLatLng = null;

    protected List<Uri> selectedImages = new ArrayList<>();
    private ImageAdapter imageAdapter;

    private static final String CLOUDINARY_UPLOAD_URL = "https://api.cloudinary.com/v1_1/du55ivt1v/image/upload";
    private static final String UPLOAD_PRESET = "Photos";

    private FusedLocationProviderClient fusedLocationProviderClient;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityAddNonFoodBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        selectedImages = new ArrayList<>();
        imageAdapter = new ImageAdapter(this, selectedImages, this::removeImage);

        binding.recyclerViewImages.setLayoutManager(new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false));
        binding.recyclerViewImages.setAdapter(imageAdapter);

        fusedLocationProviderClient = LocationServices.getFusedLocationProviderClient(this);

        binding.btnBack.setOnClickListener(v -> finish());

        String[] permissions = {
                Manifest.permission.CAMERA,
                Manifest.permission.READ_EXTERNAL_STORAGE,
                Manifest.permission.WRITE_EXTERNAL_STORAGE,
                Manifest.permission.ACCESS_FINE_LOCATION
        };
        Spinner spinnerMainCategory = findViewById(R.id.spinner_main_category);
        Spinner spinnerSubcategory = findViewById(R.id.spinner_subcategory);

        Map<String, List<String>> nonFoodCategories = getNonFoodCategories();
        List<String> mainCategories = new ArrayList<>(nonFoodCategories.keySet());

        ArrayAdapter<String> mainAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, mainCategories);
        mainAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerMainCategory.setAdapter(mainAdapter);

        spinnerMainCategory.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                String selectedMain = mainCategories.get(position);
                List<String> subcategories = nonFoodCategories.get(selectedMain);

                ArrayAdapter<String> subAdapter = new ArrayAdapter<>(AddNonFoodActivity.this,
                        android.R.layout.simple_spinner_item, subcategories);
                subAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
                spinnerSubcategory.setAdapter(subAdapter);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });

        List<String> permissionsToRequest = new ArrayList<>();

        for (String permission : permissions) {
            if (ContextCompat.checkSelfPermission(this, permission) != PackageManager.PERMISSION_GRANTED) {
                permissionsToRequest.add(permission);
            }
        }

        if (!permissionsToRequest.isEmpty()) {
            ActivityCompat.requestPermissions(this,
                    permissionsToRequest.toArray(new String[0]), 1002);
        } else {
            // All permissions already granted
            initializeWithPermissions();
        }

        // Update UI based on current permission status
        checkRequiredPermissions();

        SupportMapFragment mapFragment = (SupportMapFragment)
                getSupportFragmentManager().findFragmentById(R.id.map_container);
        if (mapFragment != null) {
            mapFragment.getMapAsync(this);
        }

        setupImageCapture();

        binding.btnSelectLocation.setOnClickListener(v -> {
            if (selectedLocation == null) {
                Intent intent = new Intent(AddNonFoodActivity.this, LocationPickerActivity.class);
                startActivityForResult(intent, REQUEST_LOCATION_PICKER);
            } else {
                Intent resultIntent = new Intent();
                resultIntent.putExtra("latitude", selectedLocation.latitude);
                resultIntent.putExtra("longitude", selectedLocation.longitude);
                setResult(RESULT_OK, resultIntent);
                finish();
            }
        });

        binding.btnPost.setOnClickListener(v -> {
            Log.d("DEBUG", "Butonul Post a fost apăsat");
            validateAndPost();
        });

        Spinner spinnerQuantity = findViewById(R.id.spinner_quantity);
        ArrayAdapter<CharSequence> quantityAdapter = ArrayAdapter.createFromResource(
                this,
                R.array.quantity_options,
                android.R.layout.simple_spinner_item);
        quantityAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerQuantity.setAdapter(quantityAdapter);

        Spinner spinnerDays = findViewById(R.id.spinner_list_for_days);
        ArrayAdapter<CharSequence> daysAdapter = ArrayAdapter.createFromResource(
                this,
                R.array.spinner_days_options,
                android.R.layout.simple_spinner_item);
        daysAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerDays.setAdapter(daysAdapter);
    }

    private void setupImageCapture() {
        binding.fabAddPhoto.setOnClickListener(v -> showImageSelectionOptions());
    }

    private void removeImage(int position) {
        if (position >= 0 && position < selectedImages.size()) {
            selectedImages.remove(position);
            imageAdapter.notifyDataSetChanged();
        }
    }

    private void showImageSelectionOptions() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Select Image Source")
                .setItems(new CharSequence[]{"Camera", "Gallery"}, (dialog, which) -> {
                    if (which == 0) {
                        Intent takePictureIntent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
                        if (takePictureIntent.resolveActivity(getPackageManager()) != null) {
                            startActivityForResult(takePictureIntent, REQUEST_IMAGE_CAPTURE);
                        } else {
                            Toast.makeText(this, "No camera app available", Toast.LENGTH_SHORT).show();
                        }
                    } else {
                        Intent intent = new Intent(Intent.ACTION_PICK);
                        intent.setType("image/*");
                        startActivityForResult(intent, REQUEST_PICK_IMAGE);
                    }
                })
                .create()
                .show();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (resultCode == RESULT_OK && data != null) {
            if (requestCode == REQUEST_LOCATION_PICKER) {
                double latitude = data.getDoubleExtra("latitude", 0.0);
                double longitude = data.getDoubleExtra("longitude", 0.0);

                if (latitude != 0.0 && longitude != 0.0) {
                    selectedLatLng = new LatLng(latitude, longitude);

                    if (mMap != null) {
                        mMap.clear();
                        mMap.addMarker(new MarkerOptions().position(selectedLatLng).title("Selected Location"));
                        mMap.moveCamera(CameraUpdateFactory.newLatLngZoom(selectedLatLng, 15f));
                    }

                    binding.btnSelectLocation.setText("Location Selected");
                } else {
                    Toast.makeText(this, "Invalid location received!", Toast.LENGTH_SHORT).show();
                }
            } else if (requestCode == REQUEST_PICK_IMAGE) {
                Uri imageUri = data.getData();
                if (imageUri != null) {
                    Log.d("DEBUG", "Galerie: imagine selectată - " + imageUri.toString());
                    selectedImages.add(imageUri);
                    imageAdapter.notifyDataSetChanged();
                } else {
                    Log.e("ERROR", "Galerie: imaginea selectată este NULL");
                    Toast.makeText(this, "Failed to load image from gallery", Toast.LENGTH_SHORT).show();
                }
            }

            if (data.getExtras() != null) {
                Bitmap imageBitmap = (Bitmap) data.getExtras().get("data");
                if (imageBitmap != null) {
                    Uri imageUri = getImageUriFromBitmap(imageBitmap);
                    if (imageUri != null) {
                        selectedImages.add(imageUri);
                        imageAdapter.notifyDataSetChanged();
                    } else {
                        Toast.makeText(this, "Error converting image to URI", Toast.LENGTH_SHORT).show();
                    }
                } else {
                    Toast.makeText(this, "Failed to capture image", Toast.LENGTH_SHORT).show();
                }
            } else {
                Toast.makeText(this, "Camera returned no data", Toast.LENGTH_SHORT).show();
            }
        } else {
            Toast.makeText(this, "Operation canceled or failed", Toast.LENGTH_SHORT).show();
        }
    }
    private Map<String, List<String>> getNonFoodCategories() {
        Map<String, List<String>> nonFoodCategories = new LinkedHashMap<>();
        nonFoodCategories.put("Select a category", Collections.singletonList("Please select a main category")); // default
        nonFoodCategories.put("Personal Care", Arrays.asList("Soap", "Shampoo", "Toothpaste", "Deodorant", "Wipes"));
        nonFoodCategories.put("Cleaning Supplies", Arrays.asList("Dish Soap", "Detergent", "Disinfectants", "Glass Cleaner"));
        nonFoodCategories.put("Kitchen Items", Arrays.asList("Utensils", "Plates", "Containers", "Pots & Pans"));
        nonFoodCategories.put("Home Essentials", Arrays.asList("Batteries", "Light Bulbs", "Extension Cords", "Tapes"));
        nonFoodCategories.put("Textiles", Arrays.asList("Towels", "Blankets", "Pillows", "Curtains"));
        nonFoodCategories.put("Clothing", Arrays.asList("Men", "Women", "Children", "Footwear", "Accessories"));
        nonFoodCategories.put("Books & Stationery", Arrays.asList("Books", "Notebooks", "Pens & Pencils", "Folders"));
        nonFoodCategories.put("Electronics", Arrays.asList("Chargers", "Cables", "Adapters", "Small Devices"));
        nonFoodCategories.put("Baby Products", Arrays.asList("Diapers", "Toys", "Clothes", "Bottles"));
        nonFoodCategories.put("Pet Supplies", Arrays.asList("Food Bowls", "Toys", "Leashes", "Bedding"));
        nonFoodCategories.put("Other Non-Food Items", Arrays.asList("Miscellaneous", "Uncategorized"));

        return nonFoodCategories;
    }

    private Uri getImageUriFromBitmap(Bitmap bitmap) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        bitmap.compress(Bitmap.CompressFormat.JPEG, 100, bytes);

        String path = MediaStore.Images.Media.insertImage(getContentResolver(), bitmap, "CapturedImage", null);
        if (path == null) {
            return null;
        }

        return Uri.parse(path);
    }

    @Override
    public void onMapReady(GoogleMap googleMap) {
        mMap = googleMap;

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            mMap.setMyLocationEnabled(true);

            fusedLocationProviderClient.getLastLocation().addOnSuccessListener(this, location -> {
                if (location != null) {
                    LatLng currentLocation = new LatLng(location.getLatitude(), location.getLongitude());
                    mMap.moveCamera(CameraUpdateFactory.newLatLngZoom(currentLocation, 15f));
                }
            });
        }

        mMap.setOnMapClickListener(latLng -> {
            mMap.clear();
            mMap.addMarker(new MarkerOptions().position(latLng).title("Selected Location"));
            selectedLocation = latLng;
        });
    }

    private void validateAndPost() {
        FirebaseAuth auth = FirebaseAuth.getInstance();
        FirebaseUser currentUser = auth.getCurrentUser();

        if (currentUser == null) {
            Toast.makeText(this, "You need to be logged in to post!", Toast.LENGTH_SHORT).show();
            return;
        }

        String userId = currentUser.getUid();

        FirebaseFirestore.getInstance()
                .collection("users")
                .document(userId)
                .get()
                .addOnSuccessListener(userSnapshot -> {
                    String username = userSnapshot.getString("username");
                    if (username == null) {
                        username = "Unknown";
                    }

                    postProduct(userId, username);
                })
                .addOnFailureListener(e -> {
                    Log.e("Firestore", "Error retrieving username", e);
                    Toast.makeText(this, "Error retrieving user info", Toast.LENGTH_SHORT).show();
                });
    }

    private void postProduct(String userId, String username) {
        String title = binding.etTitle.getText().toString().trim();
        String description = binding.etDescription.getText().toString().trim();
        String pickupTimes = binding.etPickupTimes.getText().toString().trim();
        String pickupInstructions = binding.etPickupInstructions.getText().toString().trim();
        String category = "NonFood";

        Spinner spinnerQuantity = findViewById(R.id.spinner_quantity);
        String quantity = spinnerQuantity.getSelectedItem().toString();
        if (quantity.equals("Select quantity")) {
            Toast.makeText(this, "Please select a valid quantity", Toast.LENGTH_SHORT).show();
            return;
        }

        Spinner spinnerDays = findViewById(R.id.spinner_list_for_days);
        String listForDays = spinnerDays.getSelectedItem().toString();

        if (selectedLatLng == null) {
            Toast.makeText(this, "Please select a location on the map", Toast.LENGTH_SHORT).show();
            return;
        }

        if (title.isEmpty() || pickupTimes.isEmpty()) {
            Toast.makeText(this, "Title and pickup times are required", Toast.LENGTH_SHORT).show();
            return;
        }
        Spinner spinnerMainCategory = findViewById(R.id.spinner_main_category);
        Spinner spinnerSubcategory = findViewById(R.id.spinner_subcategory);

        String mainCategory = spinnerMainCategory.getSelectedItem().toString();
        String subcategory = spinnerSubcategory.getSelectedItem().toString();
        if (mainCategory.equals("Select a category")) {
            Toast.makeText(this, "Please select a valid category", Toast.LENGTH_SHORT).show();
            return;
        }
        ArrayList<String> imageUrls = new ArrayList<>();
        Map<String, Object> product = new HashMap<>();
        product.put("title", title);
        product.put("description", description);
        product.put("pickupTimes", pickupTimes);
        product.put("pickupInstructions", pickupInstructions);
        product.put("category", category);
        product.put("latitude", selectedLatLng.latitude);
        product.put("longitude", selectedLatLng.longitude);
        product.put("userId", userId);
        product.put("username", username);
        product.put("quantity", quantity);
        product.put("listForDays", listForDays);
        product.put("postedAt", com.google.firebase.Timestamp.now());
        product.put("imageUrls", imageUrls);
        product.put("mainCategory", mainCategory);
        product.put("subcategory", subcategory);

        if (!selectedImages.isEmpty()) {
            final int[] uploadedCount = {0};
            final int totalImages = selectedImages.size();

            for (Uri imageUri : selectedImages) {
                uploadImageToCloudinary(imageUri, new CloudinaryUploadCallback() {
                    @Override
                    public void onSuccess(String imageUrl) {
                        imageUrls.add(imageUrl);
                        uploadedCount[0]++;
                        if (uploadedCount[0] == totalImages) {
                            product.put("imageUrls", imageUrls);
                            product.put("imageUrl", imageUrls.get(0));
                            saveProductToFirestore(product);
                        }
                    }

                    @Override
                    public void onFailure(String errorMessage) {
                        uploadedCount[0]++;
                        if (uploadedCount[0] == totalImages) {
                            product.put("imageUrls", imageUrls);
                            if (!imageUrls.isEmpty()) {
                                product.put("imageUrl", imageUrls.get(0));
                            }
                            saveProductToFirestore(product);
                        }
                    }
                });
            }
        } else {
            saveProductToFirestore(product);
        }
    }

    protected void saveProductToFirestore(Map<String, Object> productData) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();

        String productId = db.collection("products").document().getId();

        productData.put("id", productId);

        if (!productData.containsKey("imageUrl")) {
            List<String> imageUrls = (List<String>) productData.get("imageUrls");
            productData.put("imageUrl", imageUrls != null && !imageUrls.isEmpty() ? imageUrls.get(0) : "");
        }
        productData.put("isAvailable", true);


        db.collection("products").document(productId)
                .set(productData)
                .addOnSuccessListener(aVoid -> {
                    Toast.makeText(this, "Product added successfully!", Toast.LENGTH_SHORT).show();
                    BadgeManager.getInstance(this).incrementRecycledItems();


                    finish();
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(this, "Error adding product: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    interface CloudinaryUploadCallback {
        void onSuccess(String imageUrl);
        void onFailure(String errorMessage);
    }

    protected void uploadImageToCloudinary(Uri imageUri, CloudinaryUploadCallback callback) {

        if (imageUri == null) {
            callback.onFailure("Image URI is null");
            return;
        }

        Bitmap bitmap;
        try {
            bitmap = MediaStore.Images.Media.getBitmap(getContentResolver(), imageUri);
        } catch (IOException e) {
            callback.onFailure("Error converting image: " + e.getMessage());
            return;
        }

        ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
        bitmap.compress(Bitmap.CompressFormat.JPEG, 90, byteArrayOutputStream);
        byte[] imageBytes = byteArrayOutputStream.toByteArray();

        RequestBody requestBody = new MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("file", "image.jpg", RequestBody.create(imageBytes, MediaType.parse("image/jpeg")))
                .addFormDataPart("upload_preset", UPLOAD_PRESET)
                .build();

        Request request = new Request.Builder()
                .url(CLOUDINARY_UPLOAD_URL)
                .post(requestBody)
                .build();

        new Thread(() -> {
            OkHttpClient client = new OkHttpClient();
            try {
                Response response = client.newCall(request).execute();
                if (!response.isSuccessful()) {
                    runOnUiThread(() -> callback.onFailure("Error uploading image: " + response.message()));
                    return;
                }

                String responseBody = response.body().string();
                JSONObject jsonObject = new JSONObject(responseBody);
                String imageUrl = jsonObject.getString("secure_url");

                Log.d("DEBUG", "Image uploaded successfully: " + imageUrl);
                runOnUiThread(() -> callback.onSuccess(imageUrl));
            } catch (Exception e) {
                runOnUiThread(() -> callback.onFailure("Error uploading image: " + e.getMessage()));
            }
        }).start();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 1002) {
            Map<String, Integer> permissionResults = new HashMap<>();
            for (int i = 0; i < permissions.length; i++) {
                permissionResults.put(permissions[i], grantResults[i]);
            }

            // Handle location permission specifically for map functionality
            if (permissionResults.containsKey(Manifest.permission.ACCESS_FINE_LOCATION)) {
                if (permissionResults.get(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                    // Location permission granted, initialize map
                    if (mMap != null) {
                        try {
                            mMap.setMyLocationEnabled(true);
                            getCurrentLocation();
                        } catch (SecurityException e) {
                            Log.e("Permission", "Security exception: " + e.getMessage());
                        }
                    }
                } else {
                    // Location permission denied
                    Toast.makeText(this, "Location permission is needed to select a pickup location", Toast.LENGTH_LONG).show();
                }
            }

            // Check if all required permissions are granted
            checkRequiredPermissions();
        }
    }
    private void checkRequiredPermissions() {
        // Check if we have the necessary permissions
        boolean hasCamera = ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED;
        boolean hasStorage = ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE)
                == PackageManager.PERMISSION_GRANTED;
        boolean hasLocation = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;

        // Update UI/functionality based on permissions
        binding.fabAddPhoto.setEnabled(hasCamera || hasStorage);

        if (!hasLocation) {
            binding.btnSelectLocation.setText("Grant Location Permission");
            binding.btnSelectLocation.setOnClickListener(v -> {
                ActivityCompat.requestPermissions(this,
                        new String[]{Manifest.permission.ACCESS_FINE_LOCATION},
                        REQUEST_LOCATION_PERMISSION);
            });
        }

        // Show appropriate guidance if permissions are missing
        if (!hasCamera && !hasStorage) {
            Toast.makeText(this, "Photo upload requires camera or storage permission", Toast.LENGTH_SHORT).show();
        }
    }
    private void getCurrentLocation() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED) {
            fusedLocationProviderClient.getLastLocation().addOnSuccessListener(this, location -> {
                if (location != null) {
                    LatLng currentLocation = new LatLng(location.getLatitude(), location.getLongitude());
                    mMap.moveCamera(CameraUpdateFactory.newLatLngZoom(currentLocation, 15f));
                } else {
                    Toast.makeText(this, "Unable to get current location", Toast.LENGTH_SHORT).show();
                }
            }).addOnFailureListener(e -> {
                Toast.makeText(this, "Error getting location: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            });
        }
    }
    private void initializeWithPermissions() {
        // Set up map if we have location permission
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED) {
            SupportMapFragment mapFragment = (SupportMapFragment)
                    getSupportFragmentManager().findFragmentById(R.id.map_container);
            if (mapFragment != null) {
                mapFragment.getMapAsync(this);
            }
        }

        // Set up image capture if we have camera/storage permissions
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED) {
            setupImageCapture();
        }
    }

}