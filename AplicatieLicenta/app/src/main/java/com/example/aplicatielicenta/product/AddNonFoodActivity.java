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
import android.widget.TextView;
import android.Manifest;

import com.example.aplicatielicenta.R;
import com.example.aplicatielicenta.adapters.ImageAdapter;
import com.example.aplicatielicenta.models.BadgeManager;
import com.example.aplicatielicenta.utils.CustomToast;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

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

public class AddNonFoodActivity extends BaseProductActivity {

    protected ActivityAddNonFoodBinding binding;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityAddNonFoodBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        initializeImageRecyclerView(binding.recyclerViewImages);

        binding.btnBack.setOnClickListener(v -> finish());
        setupUI();

        SupportMapFragment mapFragment = (SupportMapFragment)
                getSupportFragmentManager().findFragmentById(R.id.map_container);
        if (mapFragment != null) {
            mapFragment.getMapAsync(this);
        }

        binding.fabAddPhoto.setOnClickListener(v -> super.showImageSelectionOptions());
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
    }

    @Override
    protected void setupUI() {
        Spinner spinnerMainCategory = findViewById(R.id.spinner_main_category);
        Spinner spinnerSubcategory = findViewById(R.id.spinner_subcategory);
        Spinner spinnerQuantity = findViewById(R.id.spinner_quantity);
        Spinner spinnerDays = findViewById(R.id.spinner_list_for_days);
        Map<String, List<String>> nonFoodCategories = getNonFoodCategories();
        List<String> mainCategories = new ArrayList<>(nonFoodCategories.keySet());

        ArrayAdapter<String> mainAdapter = new ArrayAdapter<>(this, R.layout.spinner_item, mainCategories);
        mainAdapter.setDropDownViewResource(R.layout.spinner_dropdown_item);
        spinnerMainCategory.setAdapter(mainAdapter);
        super.setSpinnerTextColor(spinnerMainCategory);
        super.setSpinnerTextColor(spinnerSubcategory);
        super.setSpinnerTextColor(spinnerQuantity);
        super.setSpinnerTextColor(spinnerDays);
        spinnerMainCategory.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                String selectedMain = mainCategories.get(position);
                List<String> subcategories = nonFoodCategories.get(selectedMain);

                ArrayAdapter<String> subAdapter = new ArrayAdapter<>(AddNonFoodActivity.this,
                        R.layout.spinner_item, subcategories);
                subAdapter.setDropDownViewResource(R.layout.spinner_dropdown_item);
                spinnerSubcategory.setAdapter(subAdapter);
                if (view instanceof TextView) {
                    ((TextView) view).setTextColor(getResources().getColor(R.color.eco_text_primary));
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
        spinnerSubcategory.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (view instanceof TextView) {
                    ((TextView) view).setTextColor(getResources().getColor(R.color.eco_text_primary));
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        ArrayAdapter<CharSequence> quantityAdapter = ArrayAdapter.createFromResource(
                this, R.array.quantity_options, R.layout.spinner_item);
        quantityAdapter.setDropDownViewResource(R.layout.spinner_dropdown_item);
        spinnerQuantity.setAdapter(quantityAdapter);

        spinnerQuantity.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (view instanceof TextView) {
                    ((TextView) view).setTextColor(getResources().getColor(R.color.eco_text_primary));
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        ArrayAdapter<CharSequence> daysAdapter = ArrayAdapter.createFromResource(
                this, R.array.spinner_days_options_non_food, R.layout.spinner_item);
        daysAdapter.setDropDownViewResource(R.layout.spinner_dropdown_item);
        spinnerDays.setAdapter(daysAdapter);

        spinnerDays.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (view instanceof TextView) {
                    ((TextView) view).setTextColor(getResources().getColor(R.color.eco_text_primary));
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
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
        nonFoodCategories.put("Furniture", Arrays.asList("Chairs", "Tables", "Shelving", "Decor"));
        nonFoodCategories.put("Tools & DIY", Arrays.asList("Hand Tools", "Power Tools", "Gardening", "Materials"));
        nonFoodCategories.put("Sports & Leisure", Arrays.asList("Sporting Goods", "Exercise Equipment", "Outdoor Gear"));
        nonFoodCategories.put("Health & Wellness", Arrays.asList("First Aid", "Vitamins", "Medical Supplies"));
        nonFoodCategories.put("Other Household", Arrays.asList("Miscellaneous", "Uncategorized"));

        return nonFoodCategories;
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
                    CustomToast.showError(this, "Invalid location received!");
                }
            } else if (requestCode == REQUEST_PICK_IMAGE) {
                Uri imageUri = data.getData();
                if (imageUri != null) {
                    Log.d("DEBUG", "Galerie: imagine selectată - " + imageUri.toString());
                    selectedImages.add(imageUri);
                    imageAdapter.notifyDataSetChanged();
                } else {
                    Log.e("ERROR", "Galerie: imaginea selectată este NULL");
                    CustomToast.showError(this, "Failed to load image from gallery");
                }
            } else if (requestCode == REQUEST_IMAGE_CAPTURE && data.getExtras() != null) {
                Bitmap imageBitmap = (Bitmap) data.getExtras().get("data");
                if (imageBitmap != null) {
                    Uri imageUri = super.getImageUriFromBitmap(imageBitmap);
                    if (imageUri != null) {
                        selectedImages.add(imageUri);
                        imageAdapter.notifyDataSetChanged();
                    } else {
                        CustomToast.showError(this, "Error converting image to URI");
                    }
                } else {
                    CustomToast.showError(this, "Failed to capture image");
                }
            }
        }
    }

    @Override
    protected void validateAndPost() {
        progressDialog.show();

        checkCurrentUser(new UserCallback() {
            @Override
            public void onSuccess(String userId, String username) {
                postProduct(userId, username);
            }

            @Override
            public void onFailure(String error) {
                progressDialog.dismiss();
            }
        });
    }

    private void postProduct(String userId, String username) {
        String title = binding.etTitle.getText().toString().trim();
        String description = binding.etDescription.getText().toString().trim();
        String pickupTimes = binding.etPickupTimes.getText().toString().trim();
        String pickupInstructions = binding.etPickupInstructions.getText().toString().trim();
        String categoryType = "NonFood";

        Spinner spinnerQuantity = findViewById(R.id.spinner_quantity);
        String quantity = spinnerQuantity.getSelectedItem().toString();

        Spinner spinnerDays = findViewById(R.id.spinner_list_for_days);
        String listForDays = spinnerDays.getSelectedItem().toString();

        Spinner spinnerMainCategory = findViewById(R.id.spinner_main_category);
        Spinner spinnerSubcategory = findViewById(R.id.spinner_subcategory);

        String mainCategory = spinnerMainCategory.getSelectedItem().toString();
        String subcategory = spinnerSubcategory.getSelectedItem().toString();

        // Form validation
        if (selectedLatLng == null) {
            progressDialog.dismiss();
            CustomToast.showError(this, "Please select a location on the map");
            return;
        }

        if (title.isEmpty() || pickupTimes.isEmpty() || description.isEmpty() || 
            pickupInstructions.isEmpty() || mainCategory.equals("Select a category") ||
                subcategory.equals("Please select a main category") || quantity.equals("Select quantity")) {
            progressDialog.dismiss();
            CustomToast.showError(this, "All fields are required");
            return;
        }

        ArrayList<String> imageUrls = new ArrayList<>();
        Map<String, Object> product = new HashMap<>();
        product.put("title", title);
        product.put("description", description);
        product.put("pickupTimes", pickupTimes);
        product.put("pickupInstructions", pickupInstructions);
        product.put("categoryType", categoryType);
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
                super.uploadImageToCloudinary(imageUri, new CloudinaryUploadCallback() {
                    @Override
                    public void onSuccess(String imageUrl) {
                        imageUrls.add(imageUrl);
                        uploadedCount[0]++;
                        if (uploadedCount[0] == totalImages) {
                            product.put("imageUrls", imageUrls);
                            product.put("imageUrl", imageUrls.get(0));
                            AddNonFoodActivity.super.saveProductToFirestore(product);
                        }
                    }

                    @Override
                    public void onFailure(String errorMessage) {
                        uploadedCount[0]++;
                        CustomToast.showError(AddNonFoodActivity.this, "Error uploading image: " + errorMessage);
                        if (uploadedCount[0] == totalImages) {
                            product.put("imageUrls", imageUrls);
                            if (!imageUrls.isEmpty()) {
                                product.put("imageUrl", imageUrls.get(0));
                            }
                            AddNonFoodActivity.super.saveProductToFirestore(product);
                        }
                    }
                });
            }
        } else {
            AddNonFoodActivity.super.saveProductToFirestore(product);
        }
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

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 1002) {
            Map<String, Integer> permissionResults = new HashMap<>();
            for (int i = 0; i < permissions.length; i++) {
                permissionResults.put(permissions[i], grantResults[i]);
            }

            if (permissionResults.containsKey(Manifest.permission.ACCESS_FINE_LOCATION)) {
                if (permissionResults.get(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {

                    if (mMap != null) {
                        try {
                            mMap.setMyLocationEnabled(true);
                            super.getCurrentLocation();
                        } catch (SecurityException e) {
                            Log.e("Permission", "Security exception: " + e.getMessage());
                        }
                    }
                } else {
                    CustomToast.showError(this, "Location permission is needed to select a pickup location");
                }
            }

            checkPermissionsForUI();
        }
    }

    private void checkPermissionsForUI() {
        boolean hasCamera = ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED;
        boolean hasStorage = ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE)
                == PackageManager.PERMISSION_GRANTED;
        boolean hasLocation = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;

        binding.fabAddPhoto.setEnabled(hasCamera || hasStorage);

        if (!hasLocation) {
            binding.btnSelectLocation.setText("Grant Location Permission");
            binding.btnSelectLocation.setOnClickListener(v -> {
                ActivityCompat.requestPermissions(this,
                        new String[]{Manifest.permission.ACCESS_FINE_LOCATION},
                        REQUEST_LOCATION_PERMISSION);
            });
        }

        if (!hasCamera && !hasStorage) {
            CustomToast.showInfo(this, "Photo upload requires camera or storage permission");
        }
    }
}
