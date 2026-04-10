package com.example.aplicatielicenta.product;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.util.Log;
import android.view.ContextThemeWrapper;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import android.Manifest;

import com.example.aplicatielicenta.R;
import com.example.aplicatielicenta.adapters.ImageAdapter;
import com.example.aplicatielicenta.models.BadgeManager;
import com.example.aplicatielicenta.utils.CustomToast;
import com.example.aplicatielicenta.utils.DatePickerHelper;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.aplicatielicenta.databinding.ActivityAddFoodBinding;
import com.example.aplicatielicenta.services.CategoryService;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class AddFoodActivity extends BaseProductActivity {

    protected ActivityAddFoodBinding binding;
    private List<MaterialButton> quantityButtons = new ArrayList<>();
    private CategoryService categoryService;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityAddFoodBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        categoryService = CategoryService.getInstance(this);
        initializeImageRecyclerView(binding.recyclerViewImages);
        binding.btnBack.setOnClickListener(v -> finish());
        setupUI();
        SupportMapFragment mapFragment = (SupportMapFragment)
                getSupportFragmentManager().findFragmentById(R.id.map_container);
        if (mapFragment != null) {
            mapFragment.getMapAsync(this);
        }

        binding.etExpirationDate.setOnClickListener(v -> {
            DatePickerHelper.showGreenCalendarDatePickerFromToday(this, binding.etExpirationDate, "dd/MM/yyyy");
        });

        binding.fabAddPhoto.setOnClickListener(v -> showImageSelectionOptions());

        binding.btnSelectLocation.setOnClickListener(v -> {
            if (selectedLocation == null) {
                Intent intent = new Intent(AddFoodActivity.this, LocationPickerActivity.class);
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

        loadCategoriesFromFirebase(spinnerMainCategory, spinnerSubcategory);
        setSpinnerTextColor(spinnerMainCategory);
        setSpinnerTextColor(spinnerSubcategory);
        setSpinnerTextColor(spinnerQuantity);
        setSpinnerTextColor(spinnerDays);
        ArrayAdapter<CharSequence> adapter = ArrayAdapter.createFromResource(
                this, R.array.spinner_days_options, R.layout.spinner_item);
        adapter.setDropDownViewResource(R.layout.spinner_dropdown_item);
        spinnerDays.setAdapter(adapter);

        spinnerDays.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (view instanceof TextView) {
                    ((TextView) view).setTextColor(getResources().getColor(R.color.eco_text_primary));
                }
                validateListForSelection();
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
    }
    private void loadCategoriesFromFirebase(Spinner spinnerMainCategory, Spinner spinnerSubcategory) {

        Map<String, List<String>> defaultCategories = new LinkedHashMap<>();
        defaultCategories.put("Loading categories...", Collections.singletonList("Please wait..."));
        List<String> defaultMainCategories = new ArrayList<>(defaultCategories.keySet());

        ArrayAdapter<String> defaultAdapter = new ArrayAdapter<>(this, R.layout.spinner_item, defaultMainCategories);
        defaultAdapter.setDropDownViewResource(R.layout.spinner_dropdown_item);
        spinnerMainCategory.setAdapter(defaultAdapter);
        setSpinnerTextColor(spinnerMainCategory);

        categoryService.loadCategories(new CategoryService.CategoriesCallback() {
            @Override
            public void onCategoriesLoaded(Map<String, List<String>> foodCategories,
                                           Map<String, List<String>> nonFoodCategories,
                                           Map<String, List<String>> allCategories) {
                Map<String, List<String>> categories = new LinkedHashMap<>();
                categories.put("Select a category", Collections.singletonList("Please select a main category"));

                for (Map.Entry<String, List<String>> entry : foodCategories.entrySet()) {
                    if (!"All Categories".equals(entry.getKey())) {
                        categories.put(entry.getKey(), entry.getValue());
                    }
                }

                List<String> mainCategories = new ArrayList<>(categories.keySet());
                ArrayAdapter<String> mainCategoryAdapter = new ArrayAdapter<>(AddFoodActivity.this,
                        R.layout.spinner_item, mainCategories);
                mainCategoryAdapter.setDropDownViewResource(R.layout.spinner_dropdown_item);

                runOnUiThread(() -> {
                    spinnerMainCategory.setAdapter(mainCategoryAdapter);
                    AddFoodActivity.this.setSpinnerTextColor(spinnerMainCategory);
                    spinnerMainCategory.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
                        @Override
                        public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                            String selectedMain = mainCategories.get(position);
                            List<String> subcategories = categories.get(selectedMain);

                            ArrayAdapter<String> subAdapter = new ArrayAdapter<>(AddFoodActivity.this,
                                    R.layout.spinner_item, subcategories);
                            subAdapter.setDropDownViewResource(R.layout.spinner_dropdown_item);
                            spinnerSubcategory.setAdapter(subAdapter);
                            setSpinnerTextColor(spinnerSubcategory);
                            if (view instanceof TextView) {
                                ((TextView) view).setTextColor(getResources().getColor(R.color.eco_text_primary));
                            }
                        }
                        @Override
                        public void onNothingSelected(AdapterView<?> parent) {
                        }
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
                });
            }

            @Override
            public void onError(String errorMessage) {
                Log.e("AddFoodActivity", "Error loading categories: " + errorMessage);
                Map<String, List<String>> foodCategories = getFoodCategories();
                List<String> mainCategories = new ArrayList<>(foodCategories.keySet());

                runOnUiThread(() -> {
                    ArrayAdapter<String> mainCategoryAdapter = new ArrayAdapter<>(AddFoodActivity.this,
                            R.layout.spinner_item, mainCategories);
                    mainCategoryAdapter.setDropDownViewResource(R.layout.spinner_dropdown_item);
                    spinnerMainCategory.setAdapter(mainCategoryAdapter);
                    spinnerMainCategory.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
                        @Override
                        public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                            String selectedMain = mainCategories.get(position);
                            List<String> subcategories = foodCategories.get(selectedMain);

                            ArrayAdapter<String> subAdapter = new ArrayAdapter<>(AddFoodActivity.this,
                                    R.layout.spinner_item, subcategories);
                            subAdapter.setDropDownViewResource(R.layout.spinner_dropdown_item);
                            spinnerSubcategory.setAdapter(subAdapter);
                            setSpinnerTextColor(spinnerSubcategory);
                            if (view instanceof TextView) {
                                ((TextView) view).setTextColor(getResources().getColor(R.color.eco_text_primary));
                            }
                        }

                        @Override
                        public void onNothingSelected(AdapterView<?> parent) {
                        }
                    });
                });
            }
        });
    }
    private Map<String, List<String>> getFoodCategories() {
        Map<String, List<String>> foodCategories = new LinkedHashMap<>();
        foodCategories.put("Select a category", Collections.singletonList("Please select a main category")); // default dummy
        foodCategories.put("Fruits", Arrays.asList("Fresh Fruits", "Dried Fruits", "Citrus", "Berries"));
        foodCategories.put("Vegetables", Arrays.asList("Leafy Greens", "Root Vegetables", "Frozen Vegetables", "Legumes"));
        foodCategories.put("Meat & Poultry", Arrays.asList("Beef", "Chicken", "Pork", "Turkey", "Other Meats"));
        foodCategories.put("Fish & Seafood", Arrays.asList("Fresh Fish", "Frozen Fish", "Canned Fish", "Seafood"));
        foodCategories.put("Dairy & Eggs", Arrays.asList("Milk", "Cheese", "Yogurt", "Eggs", "Butter"));
        foodCategories.put("Bakery & Pastry", Arrays.asList("Bread", "Croissants", "Cakes", "Biscuits"));
        foodCategories.put("Cereals & Grains", Arrays.asList("Breakfast Cereals", "Rice", "Pasta", "Oats", "Flour"));
        foodCategories.put("Canned & Preserved", Arrays.asList("Canned Vegetables", "Canned Meat", "Jams", "Pickles"));
        foodCategories.put("Frozen Foods", Arrays.asList("Ready Meals", "Vegetables", "Meat", "Ice Cream"));
        foodCategories.put("Snacks & Sweets", Arrays.asList("Chips", "Chocolate", "Candies", "Nuts & Seeds"));
        foodCategories.put("Drinks & Beverages", Arrays.asList("Water", "Juice", "Soda", "Tea", "Coffee", "Alcohol"));
        foodCategories.put("Condiments & Sauces", Arrays.asList("Ketchup", "Mayonnaise", "Soy Sauce", "Hot Sauce"));
        foodCategories.put("Cooking Ingredients", Arrays.asList("Oil", "Sugar", "Salt", "Spices", "Baking Powder"));
        foodCategories.put("Baby Food", Arrays.asList("Infant Formula", "Purees", "Snacks for babies"));
        foodCategories.put("Prepared Meals", Arrays.asList("Cooked Dishes", "Leftovers", "Packaged Meals"));
        foodCategories.put("Diet & Special Needs", Arrays.asList("Gluten Free", "Vegan", "Low Sugar", "Lactose Free"));
        foodCategories.put("Other Food Items", Arrays.asList("Miscellaneous", "Uncategorized"));
        return foodCategories;
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == REQUEST_LOCATION_PICKER && resultCode == RESULT_OK && data != null) {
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
        } else {
            super.onActivityResult(requestCode, resultCode, data);
        }
    }

    @Override
    protected void validateAndPost() {
        Log.d("DEBUG", "Intrat în validateAndPost()");

        progressDialog.show();
        if (!validateListForDays()) {
            progressDialog.dismiss();
            return;
        }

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
    private boolean validateListForDays() {
        String expirationDateText = binding.etExpirationDate.getText().toString().trim();
        if (expirationDateText.isEmpty()) {
            CustomToast.showError(this, "Please select an expiration date");
            return false;
        }

        Spinner spinnerDays = findViewById(R.id.spinner_list_for_days);
        String listForDaysText = spinnerDays.getSelectedItem().toString();

        int listForDays = Integer.parseInt(listForDaysText.split(" ")[0]);

        try {
            String[] dateParts = expirationDateText.split("/");
            if (dateParts.length != 3) {
                CustomToast.showError(this, "Invalid date format");
                return false;
            }

            int day = Integer.parseInt(dateParts[0]);
            int month = Integer.parseInt(dateParts[1]) - 1;
            int year = Integer.parseInt(dateParts[2]);
            Calendar today = Calendar.getInstance();

            Calendar expiration = Calendar.getInstance();
            expiration.set(year, month, day);

            long diffInMillis = expiration.getTimeInMillis() - today.getTimeInMillis();
            int diffInDays = (int) (diffInMillis / (24 * 60 * 60 * 1000));

            if (listForDays > diffInDays) {
                new AlertDialog.Builder(this)
                        .setTitle("Invalid Listing Duration")
                        .setMessage("The listing duration (" + listForDays + " days) exceeds the expiration date. Please select a shorter duration or change the expiration date.")
                        .setPositiveButton("OK", (dialog, which) -> dialog.dismiss())
                        .setIcon(android.R.drawable.ic_dialog_alert)
                        .show();
                return false;
            }
            return true;
        } catch (Exception e) {
            Log.e("Date Validation", "Error validating date: " + e.getMessage());
            CustomToast.showError(this, "Error validating date");
            return false;
        }
    }

    private void postProduct(String userId, String username) {
        String title = binding.etTitle.getText().toString().trim();
        String description = binding.etDescription.getText().toString().trim();
        String expirationDate = binding.etExpirationDate.getText().toString().trim();
        String pickupTimes = binding.etPickupTimes.getText().toString().trim();
        String pickupInstructions = binding.etPickupInstructions.getText().toString().trim();
        String categoryType = "Food";

        Spinner spinnerMainCategory = findViewById(R.id.spinner_main_category);
        Spinner spinnerSubcategory = findViewById(R.id.spinner_subcategory);
        Spinner spinnerQuantity = findViewById(R.id.spinner_quantity);
        Spinner spinnerDays = findViewById(R.id.spinner_list_for_days);

        String mainCategory = spinnerMainCategory.getSelectedItem().toString();
        String subcategory = spinnerSubcategory.getSelectedItem().toString();
        String quantity = spinnerQuantity.getSelectedItem().toString();
        String listForDays = spinnerDays.getSelectedItem().toString();

        if (selectedLatLng == null) {
            progressDialog.dismiss();
            CustomToast.showError(this, "Please select a location on the map");
            return;
        }

        if (title.isEmpty() || expirationDate.isEmpty() || pickupTimes.isEmpty() ||
                description.isEmpty() || pickupInstructions.isEmpty() ||
                mainCategory.equals("Select a category") ||
                subcategory.equals("Please select a main category") ||
                quantity.equals("Select quantity")) {
            progressDialog.dismiss();
            CustomToast.showError(this, "All fields are required");
            return;
        }

        ArrayList<String> imageUrls = new ArrayList<>();
        Map<String, Object> product = new HashMap<>();
        product.put("title", title);
        product.put("description", description);
        product.put("expirationDate", expirationDate);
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
                super.uploadImageToCloudinary(imageUri, new BaseProductActivity.CloudinaryUploadCallback() {
                    @Override
                    public void onSuccess(String imageUrl) {
                        imageUrls.add(imageUrl);
                        uploadedCount[0]++;
                        if (uploadedCount[0] == totalImages) {
                            product.put("imageUrls", imageUrls);
                            product.put("imageUrl", imageUrls.get(0));
                            AddFoodActivity.super.saveProductToFirestore(product);
                        }
                    }

                    @Override
                    public void onFailure(String errorMessage) {
                        uploadedCount[0]++;
                        CustomToast.showError(AddFoodActivity.this, "Error uploading image: " + errorMessage);
                        if (uploadedCount[0] == totalImages) {
                            product.put("imageUrls", imageUrls);
                            if (!imageUrls.isEmpty()) {
                                product.put("imageUrl", imageUrls.get(0));
                            }
                            AddFoodActivity.super.saveProductToFirestore(product);
                        }
                    }
                });
            }
        } else {
            AddFoodActivity.super.saveProductToFirestore(product);
        }
    }

    private void validateListForSelection() {
        String expirationDateText = binding.etExpirationDate.getText().toString().trim();
        if (expirationDateText.isEmpty()) {
            return;
        }

        Spinner spinnerDays = findViewById(R.id.spinner_list_for_days);
        String listForDaysText = spinnerDays.getSelectedItem().toString();

        int listForDays = Integer.parseInt(listForDaysText.split(" ")[0]);

        try {
            String[] dateParts = expirationDateText.split("/");
            if (dateParts.length != 3) {
                return;
            }

            int day = Integer.parseInt(dateParts[0]);
            int month = Integer.parseInt(dateParts[1]) - 1;
            int year = Integer.parseInt(dateParts[2]);

            Calendar today = Calendar.getInstance();

            Calendar expiration = Calendar.getInstance();
            expiration.set(year, month, day);
            long diffInMillis = expiration.getTimeInMillis() - today.getTimeInMillis();
            int diffInDays = (int) (diffInMillis / (24 * 60 * 60 * 1000));
            if (listForDays > diffInDays) {
                CustomToast.showInfo(this,
                        "Warning: The selected listing duration (" + listForDays +
                                " days) exceeds the expiration date (" + diffInDays + " days from now)");
            }
        } catch (Exception e) {
            Log.e("Date Validation", "Error validating date on selection: " + e.getMessage());
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);

        if (requestCode == REQUEST_LOCATION_PERMISSION) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                if (mMap != null) {
                    if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                        mMap.setMyLocationEnabled(true);
                        fusedLocationProviderClient.getLastLocation().addOnSuccessListener(this, location -> {
                            if (location != null) {
                                LatLng currentLocation = new LatLng(location.getLatitude(), location.getLongitude());
                                mMap.moveCamera(CameraUpdateFactory.newLatLngZoom(currentLocation, 15f));
                            }
                        });
                    }
                }
            } else {
                CustomToast.showError(this, "Location permission denied. You can still use the app but some features will be limited.");
            }
        } else if (requestCode == 1002) {
            boolean allGranted = true;
            for (int result : grantResults) {
                if (result != PackageManager.PERMISSION_GRANTED) {
                    allGranted = false;
                    break;
                }
            }

            if (allGranted) {
                CustomToast.showInfo(this, "Storage and camera permissions granted!");
            } else {
                new AlertDialog.Builder(this)
                        .setTitle("Permissions Required")
                        .setMessage("Storage and camera permissions are necessary to add photos to your listing. Without these permissions, you can still create a listing but won't be able to add photos.")
                        .setPositiveButton("Try Again", (dialog, which) -> {
                            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                                ActivityCompat.requestPermissions(this,
                                        new String[]{Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.CAMERA}, 1002);
                            } else {
                                ActivityCompat.requestPermissions(this,
                                        new String[]{Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.CAMERA}, 1002);
                            }
                        })
                        .setNegativeButton("Continue Without Photos", (dialog, which) -> {
                            CustomToast.showInfo(this, "You can continue without adding photos");
                        })
                        .setCancelable(false)
                        .show();
            }
        }
    }
}
