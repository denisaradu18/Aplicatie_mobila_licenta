package com.example.aplicatielicenta.main;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Geocoder;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.aplicatielicenta.utils.GridSpacingItemDecoration;
import com.example.aplicatielicenta.R;
import com.example.aplicatielicenta.adapters.ProductAdapter;
import com.example.aplicatielicenta.models.BadgeManager;
import com.example.aplicatielicenta.models.Product;
import com.example.aplicatielicenta.notification.NotificationActivity;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.bottomsheet.BottomSheetDialog;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.messaging.FirebaseMessaging;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class HomeFragment extends Fragment {
    private static final String TAG = "HomeFragment";
    private EditText searchBar;
    private MaterialButton btnAll, btnFood, btnNonFood;
    private RecyclerView rvFood, rvNonFood, rvExpiring;
    private ProductAdapter foodAdapter, nonFoodAdapter, expiringAdapter;
    private List<Product> fullProductList = new ArrayList<>();
    private List<Product> foodList = new ArrayList<>();
    private List<Product> nonFoodList = new ArrayList<>();
    private List<Product> expiringList = new ArrayList<>();

    private double userLatitude = 0.0;
    private double userLongitude = 0.0;
    private String selectedCategoryType = "all";
    private String selectedMainCategory = "All Categories";
    private String selectedSubcategory = "All Subcategories";
    private String selectedSortBy = "newest";
    private int maxDistanceKm = 10;

    private Map<String, List<String>> foodCategoryMap = new LinkedHashMap<>();
    private Map<String, List<String>> nonFoodCategoryMap = new LinkedHashMap<>();
    private Map<String, List<String>> allCategoryMap = new LinkedHashMap<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_home, container, false);

        View toolbar = view.findViewById(R.id.include_toolbar);
        ToolbarManager toolbarManager = new ToolbarManager(requireContext(), toolbar);
        toolbarManager.initGreetingAndLocation(this);
        toolbarManager.setNotificationClick(v -> {
            Intent i = new Intent(requireContext(), NotificationActivity.class);
            startActivity(i);
        });

        searchBar = view.findViewById(R.id.search_bar);
        btnAll = view.findViewById(R.id.btn_all);
        btnFood = view.findViewById(R.id.btn_food);
        btnNonFood = view.findViewById(R.id.btn_non_food);

        rvFood = view.findViewById(R.id.rv_food);
        rvNonFood = view.findViewById(R.id.rv_non_food);
        rvExpiring = view.findViewById(R.id.rv_expiring);

        rvFood.setLayoutManager(new LinearLayoutManager(getContext(), LinearLayoutManager.HORIZONTAL, false));
        rvNonFood.setLayoutManager(new LinearLayoutManager(getContext(), LinearLayoutManager.HORIZONTAL, false));
        rvExpiring.setLayoutManager(new LinearLayoutManager(getContext(), LinearLayoutManager.HORIZONTAL, false));

        int spacingInPixels = getResources().getDimensionPixelSize(R.dimen.grid_spacing) / 2;
        rvFood.addItemDecoration(new GridSpacingItemDecoration(spacingInPixels));
        rvNonFood.addItemDecoration(new GridSpacingItemDecoration(spacingInPixels));
        rvExpiring.addItemDecoration(new GridSpacingItemDecoration(spacingInPixels));

        foodAdapter = new ProductAdapter(new ArrayList<>(20), userLatitude, userLongitude);
        nonFoodAdapter = new ProductAdapter(new ArrayList<>(20), userLatitude, userLongitude);
        expiringAdapter = new ProductAdapter(new ArrayList<>(10), userLatitude, userLongitude);

        rvFood.setAdapter(foodAdapter);
        rvNonFood.setAdapter(nonFoodAdapter);
        rvExpiring.setAdapter(expiringAdapter);

        initializeCategoryMaps();

        setupAdvancedFilterButton(view);

        requestLocationPermissionAsync();

        loadProducts();

        setupSearch();
        setupChips();

        requestNotificationPermission();
        subscribeToTopics();

        subscribeToProductCategory("Food");
        subscribeToProductCategory("NonFood");

        return view;
    }

    private void initializeCategoryMaps() {
        foodCategoryMap.put("All Categories", Arrays.asList("All Subcategories"));
        foodCategoryMap.put("Fruits", Arrays.asList("All Subcategories", "Fresh Fruits", "Dried Fruits", "Citrus", "Berries"));
        foodCategoryMap.put("Vegetables", Arrays.asList("All Subcategories", "Leafy Greens", "Root Vegetables", "Frozen Vegetables", "Legumes"));
        foodCategoryMap.put("Meat & Poultry", Arrays.asList("All Subcategories", "Beef", "Chicken", "Pork", "Turkey", "Other Meats"));
        foodCategoryMap.put("Fish & Seafood", Arrays.asList("All Subcategories", "Fresh Fish", "Frozen Fish", "Canned Fish", "Seafood"));
        foodCategoryMap.put("Dairy & Eggs", Arrays.asList("All Subcategories", "Milk", "Cheese", "Yogurt", "Eggs", "Butter"));
        foodCategoryMap.put("Bakery & Pastry", Arrays.asList("All Subcategories", "Bread", "Croissants", "Cakes", "Biscuits"));
        foodCategoryMap.put("Cereals & Grains", Arrays.asList("All Subcategories", "Breakfast Cereals", "Rice", "Pasta", "Oats", "Flour"));
        foodCategoryMap.put("Canned & Preserved", Arrays.asList("All Subcategories", "Canned Vegetables", "Canned Meat", "Jams", "Pickles"));
        foodCategoryMap.put("Frozen Foods", Arrays.asList("All Subcategories", "Ready Meals", "Vegetables", "Meat", "Ice Cream"));
        foodCategoryMap.put("Snacks & Sweets", Arrays.asList("All Subcategories", "Chips", "Chocolate", "Candies", "Nuts & Seeds"));
        foodCategoryMap.put("Drinks & Beverages", Arrays.asList("All Subcategories", "Water", "Juice", "Soda", "Tea", "Coffee", "Alcohol"));
        foodCategoryMap.put("Condiments & Sauces", Arrays.asList("All Subcategories", "Ketchup", "Mayonnaise", "Soy Sauce", "Hot Sauce"));
        foodCategoryMap.put("Cooking Ingredients", Arrays.asList("All Subcategories", "Oil", "Sugar", "Salt", "Spices", "Baking Powder"));
        foodCategoryMap.put("Baby Food", Arrays.asList("All Subcategories", "Infant Formula", "Purees", "Snacks for babies"));
        foodCategoryMap.put("Prepared Meals", Arrays.asList("All Subcategories", "Cooked Dishes", "Leftovers", "Packaged Meals"));
        foodCategoryMap.put("Diet & Special Needs", Arrays.asList("All Subcategories", "Gluten Free", "Vegan", "Low Sugar", "Lactose Free"));
        foodCategoryMap.put("Other Food Items", Arrays.asList("All Subcategories", "Miscellaneous", "Uncategorized"));

        nonFoodCategoryMap.put("All Categories", Arrays.asList("All Subcategories"));
        nonFoodCategoryMap.put("Personal Care", Arrays.asList("All Subcategories", "Soap", "Shampoo", "Toothpaste", "Deodorant", "Wipes"));
        nonFoodCategoryMap.put("Cleaning Supplies", Arrays.asList("All Subcategories", "Dish Soap", "Detergent", "Disinfectants", "Glass Cleaner"));
        nonFoodCategoryMap.put("Kitchen Items", Arrays.asList("All Subcategories", "Utensils", "Plates", "Containers", "Pots & Pans"));
        nonFoodCategoryMap.put("Home Essentials", Arrays.asList("All Subcategories", "Batteries", "Light Bulbs", "Extension Cords", "Tapes"));
        nonFoodCategoryMap.put("Textiles", Arrays.asList("All Subcategories", "Towels", "Blankets", "Pillows", "Curtains"));
        nonFoodCategoryMap.put("Clothing", Arrays.asList("All Subcategories", "Men", "Women", "Children", "Footwear", "Accessories"));
        nonFoodCategoryMap.put("Books & Stationery", Arrays.asList("All Subcategories", "Books", "Notebooks", "Pens & Pencils", "Folders"));
        nonFoodCategoryMap.put("Electronics", Arrays.asList("All Subcategories", "Chargers", "Cables", "Adapters", "Small Devices"));
        nonFoodCategoryMap.put("Baby Products", Arrays.asList("All Subcategories", "Diapers", "Toys", "Clothes", "Bottles"));
        nonFoodCategoryMap.put("Pet Supplies", Arrays.asList("All Subcategories", "Food Bowls", "Toys", "Leashes", "Bedding"));
        nonFoodCategoryMap.put("Furniture", Arrays.asList("All Subcategories", "Chairs", "Tables", "Shelving", "Decor"));
        nonFoodCategoryMap.put("Tools & DIY", Arrays.asList("All Subcategories", "Hand Tools", "Power Tools", "Gardening", "Materials"));
        nonFoodCategoryMap.put("Sports & Leisure", Arrays.asList("All Subcategories", "Sporting Goods", "Exercise Equipment", "Outdoor Gear"));
        nonFoodCategoryMap.put("Health & Wellness", Arrays.asList("All Subcategories", "First Aid", "Vitamins", "Medical Supplies"));
        nonFoodCategoryMap.put("Other Household", Arrays.asList("All Subcategories", "Miscellaneous", "Uncategorized"));

        allCategoryMap.putAll(foodCategoryMap);
        allCategoryMap.putAll(nonFoodCategoryMap);
    }

    private void setupAdvancedFilterButton(View view) {
        ImageButton btnAdvancedFilter = view.findViewById(R.id.btn_advanced_filter);
        if (btnAdvancedFilter != null) {
            btnAdvancedFilter.setOnClickListener(v -> showAdvancedFilterDialog());
        }
    }

    private void showAdvancedFilterDialog() {
        if (!isAdded() || getContext() == null) return;

        BottomSheetDialog bottomSheetDialog = new BottomSheetDialog(requireContext());
        View bottomSheetView = LayoutInflater.from(requireContext()).inflate(R.layout.bottom_sheet_advanced_filters, null);
        bottomSheetDialog.setContentView(bottomSheetView);

        setupCategoryTypeRadioGroup(bottomSheetView);
        setupMainCategorySpinner(bottomSheetView);
        setupSubcategorySpinner(bottomSheetView);
        setupSortByRadioGroup(bottomSheetView);
        setupDistanceSeekBar(bottomSheetView);
        setupApplyButton(bottomSheetView, bottomSheetDialog);

        bottomSheetDialog.show();
    }

    private void setupCategoryTypeRadioGroup(View bottomSheetView) {
        RadioGroup radioGroupCategoryType = bottomSheetView.findViewById(R.id.radio_group_category_type);
        RadioButton radioAll = bottomSheetView.findViewById(R.id.radio_all);
        RadioButton radioFood = bottomSheetView.findViewById(R.id.radio_food);
        RadioButton radioNonFood = bottomSheetView.findViewById(R.id.radio_non_food);

        switch (selectedCategoryType) {
            case "all":
                radioAll.setChecked(true);
                break;
            case "food":
                radioFood.setChecked(true);
                break;
            case "nonfood":
                radioNonFood.setChecked(true);
                break;
        }

        radioGroupCategoryType.setOnCheckedChangeListener((group, checkedId) -> {
            if (checkedId == R.id.radio_all) {
                selectedCategoryType = "all";
            } else if (checkedId == R.id.radio_food) {
                selectedCategoryType = "food";
            } else if (checkedId == R.id.radio_non_food) {
                selectedCategoryType = "nonfood";
            }
            updateMainCategorySpinner(bottomSheetView);
        });
    }

    private void setupMainCategorySpinner(View bottomSheetView) {
        Spinner spinnerMainCategory = bottomSheetView.findViewById(R.id.spinner_main_category);
        updateMainCategorySpinner(bottomSheetView);

        spinnerMainCategory.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                selectedMainCategory = parent.getItemAtPosition(position).toString();
                updateSubcategorySpinner(bottomSheetView);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
    }

    private void updateMainCategorySpinner(View bottomSheetView) {
        Spinner spinnerMainCategory = bottomSheetView.findViewById(R.id.spinner_main_category);
        Map<String, List<String>> categoryMap = getCategoryMapForType(selectedCategoryType);

        List<String> mainCategories = new ArrayList<>(categoryMap.keySet());
        ArrayAdapter<String> adapter = new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_item, mainCategories);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerMainCategory.setAdapter(adapter);

        int position = mainCategories.indexOf(selectedMainCategory);
        if (position >= 0) {
            spinnerMainCategory.setSelection(position);
        } else {
            spinnerMainCategory.setSelection(0);
            selectedMainCategory = mainCategories.get(0);
        }
    }

    private void setupSubcategorySpinner(View bottomSheetView) {
        updateSubcategorySpinner(bottomSheetView);

        Spinner spinnerSubcategory = bottomSheetView.findViewById(R.id.spinner_subcategory);
        spinnerSubcategory.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                selectedSubcategory = parent.getItemAtPosition(position).toString();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
    }

    private void updateSubcategorySpinner(View bottomSheetView) {
        Spinner spinnerSubcategory = bottomSheetView.findViewById(R.id.spinner_subcategory);
        Map<String, List<String>> categoryMap = getCategoryMapForType(selectedCategoryType);

        List<String> subcategories = categoryMap.getOrDefault(selectedMainCategory, Arrays.asList("All Subcategories"));
        ArrayAdapter<String> adapter = new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_item, subcategories);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerSubcategory.setAdapter(adapter);

        int position = subcategories.indexOf(selectedSubcategory);
        if (position >= 0) {
            spinnerSubcategory.setSelection(position);
        } else {
            spinnerSubcategory.setSelection(0);
            selectedSubcategory = subcategories.get(0);
        }
    }

    private Map<String, List<String>> getCategoryMapForType(String categoryType) {
        switch (categoryType) {
            case "food":
                return foodCategoryMap;
            case "nonfood":
                return nonFoodCategoryMap;
            default:
                return allCategoryMap;
        }
    }

    private void setupSortByRadioGroup(View bottomSheetView) {
        RadioGroup radioGroupSortBy = bottomSheetView.findViewById(R.id.radio_group_sort_by);
        RadioButton radioNewest = bottomSheetView.findViewById(R.id.radio_newest_first);
        RadioButton radioClosest = bottomSheetView.findViewById(R.id.radio_closest_first);
        RadioButton radioExpiring = bottomSheetView.findViewById(R.id.radio_expiring_soon);

        switch (selectedSortBy) {
            case "newest":
                radioNewest.setChecked(true);
                break;
            case "closest":
                radioClosest.setChecked(true);
                break;
            case "expiring":
                radioExpiring.setChecked(true);
                break;
        }

        radioGroupSortBy.setOnCheckedChangeListener((group, checkedId) -> {
            if (checkedId == R.id.radio_newest_first) {
                selectedSortBy = "newest";
            } else if (checkedId == R.id.radio_closest_first) {
                selectedSortBy = "closest";
            } else if (checkedId == R.id.radio_expiring_soon) {
                selectedSortBy = "expiring";
            }
        });
    }

    private void setupDistanceSeekBar(View bottomSheetView) {
        SeekBar seekBarDistance = bottomSheetView.findViewById(R.id.seek_bar_distance);
        TextView textDistance = bottomSheetView.findViewById(R.id.text_distance_value);

        seekBarDistance.setMax(99);
        seekBarDistance.setProgress(maxDistanceKm - 1);
        textDistance.setText(maxDistanceKm + " km");

        seekBarDistance.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                maxDistanceKm = progress + 1;
                textDistance.setText(maxDistanceKm + " km");
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
            }
        });
    }

    private void setupApplyButton(View bottomSheetView, BottomSheetDialog bottomSheetDialog) {
        Button btnApply = bottomSheetView.findViewById(R.id.btn_apply_filters);
        Button btnReset = bottomSheetView.findViewById(R.id.btn_reset_filters);

        btnApply.setOnClickListener(v -> {
            applyAdvancedFilters();
            bottomSheetDialog.dismiss();
        });

        btnReset.setOnClickListener(v -> {
            resetFilters(bottomSheetView);
        });
    }

    private void resetFilters(View bottomSheetView) {
        selectedCategoryType = "all";
        selectedMainCategory = "All Categories";
        selectedSubcategory = "All Subcategories";
        selectedSortBy = "newest";
        maxDistanceKm = 10;

        RadioGroup radioGroupCategoryType = bottomSheetView.findViewById(R.id.radio_group_category_type);
        RadioButton radioAll = bottomSheetView.findViewById(R.id.radio_all);
        radioAll.setChecked(true);

        RadioGroup radioGroupSortBy = bottomSheetView.findViewById(R.id.radio_group_sort_by);
        RadioButton radioNewest = bottomSheetView.findViewById(R.id.radio_newest_first);
        radioNewest.setChecked(true);

        SeekBar seekBarDistance = bottomSheetView.findViewById(R.id.seek_bar_distance);
        TextView textDistance = bottomSheetView.findViewById(R.id.text_distance_value);
        seekBarDistance.setProgress(9);
        textDistance.setText("10 km");
        updateMainCategorySpinner(bottomSheetView);
        updateSubcategorySpinner(bottomSheetView);
        resetToOriginalProductDisplay();

        Toast.makeText(requireContext(), "Filters reset to default", Toast.LENGTH_SHORT).show();
    }

    private void applyAdvancedFilters() {
        List<Product> filteredProducts = new ArrayList<>();

        List<Product> sourceList;
        if (selectedCategoryType.equals("food")) {
            sourceList = new ArrayList<>(foodList);
        } else if (selectedCategoryType.equals("nonfood")) {
            sourceList = new ArrayList<>(nonFoodList);
        } else {
            sourceList = new ArrayList<>(fullProductList);
        }

        for (Product product : sourceList) {
            if (shouldIncludeProduct(product)) {
                filteredProducts.add(product);
            }
        }

        sortProducts(filteredProducts);

        updateUIWithFilteredProducts(filteredProducts);
    }

    private boolean shouldIncludeProduct(Product product) {

        if (!selectedMainCategory.equals("All Categories")) {
            if (product.getMainCategory() == null ||
                    !product.getMainCategory().equalsIgnoreCase(selectedMainCategory)) {
                return false;
            }
        }

        if (!selectedSubcategory.equals("All Subcategories")) {
            if (product.getSubcategory() == null ||
                    !product.getSubcategory().equalsIgnoreCase(selectedSubcategory)) {
                return false;
            }
        }

        if (userLatitude != 0 && userLongitude != 0 &&
                product.getLatitude() != 0 && product.getLongitude() != 0) {
            float[] results = new float[1];
            android.location.Location.distanceBetween(
                    userLatitude, userLongitude,
                    product.getLatitude(), product.getLongitude(),
                    results
            );
            float distanceInKm = results[0] / 1000;
            if (distanceInKm > maxDistanceKm) {
                return false;
            }
        }

        return true;
    }

    private void sortProducts(List<Product> products) {
        switch (selectedSortBy) {
            case "newest":
                Collections.sort(products, (p1, p2) -> {
                    if (p1.getPostedAt() == null || p2.getPostedAt() == null) return 0;
                    return p2.getPostedAt().compareTo(p1.getPostedAt());
                });
                break;
            case "closest":
                if (userLatitude != 0 && userLongitude != 0) {
                    Collections.sort(products, (p1, p2) -> {
                        float[] results1 = new float[1];
                        float[] results2 = new float[1];
                        android.location.Location.distanceBetween(
                                userLatitude, userLongitude,
                                p1.getLatitude(), p1.getLongitude(),
                                results1
                        );
                        android.location.Location.distanceBetween(
                                userLatitude, userLongitude,
                                p2.getLatitude(), p2.getLongitude(),
                                results2
                        );
                        return Float.compare(results1[0], results2[0]);
                    });
                }
                break;
            case "expiring":
                Collections.sort(products, (p1, p2) -> {
                    if (p1.getExpirationDate() == null) return 1;
                    if (p2.getExpirationDate() == null) return -1;
                    try {
                        SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
                        Date date1 = sdf.parse(p1.getExpirationDate());
                        Date date2 = sdf.parse(p2.getExpirationDate());
                        if (date1 == null || date2 == null) return 0;
                        return date1.compareTo(date2);
                    } catch (ParseException e) {
                        return 0;
                    }
                });
                break;
        }
    }

    private void updateUIWithFilteredProducts(List<Product> filteredProducts) {
        if (!isAdded() || getActivity() == null) return;

        getActivity().runOnUiThread(() -> {
            List<Product> filteredFood = new ArrayList<>();
            List<Product> filteredNonFood = new ArrayList<>();

            for (Product product : filteredProducts) {
                if (isFoodProduct(product)) {
                    filteredFood.add(product);
                } else {
                    filteredNonFood.add(product);
                }
            }

            if (foodAdapter != null) {
                foodAdapter.updateList(filteredFood);
            }
            if (nonFoodAdapter != null) {
                nonFoodAdapter.updateList(filteredNonFood);
            }

            updateSectionVisibility(filteredFood, filteredNonFood);

            View expiringSection = getView().findViewById(R.id.expiring_section);
            if (expiringSection != null) {
                expiringSection.setVisibility(View.GONE);
            }

            Log.d(TAG, "Updated UI with " + filteredProducts.size() + " filtered products");
        });
    }

    private boolean isFoodProduct(Product product) {
        String categoryType = (product.getCategoryType() != null) ? product.getCategoryType() : product.getCategory();
        if (categoryType != null && categoryType.toLowerCase().equals("food")) {
            return true;
        }

        String mainCategory = product.getMainCategory();
        if (mainCategory != null && foodCategoryMap.containsKey(mainCategory)) {
            return true;
        }

        return false;
    }

    private void updateSectionVisibility(List<Product> filteredFood, List<Product> filteredNonFood) {
        View foodSection = getView().findViewById(R.id.food_section);
        View nonFoodSection = getView().findViewById(R.id.non_food_section);

        if (foodSection != null) {
            foodSection.setVisibility(filteredFood.isEmpty() ? View.GONE : View.VISIBLE);
        }
        if (nonFoodSection != null) {
            nonFoodSection.setVisibility(filteredNonFood.isEmpty() ? View.GONE : View.VISIBLE);
        }
    }

    private void resetToOriginalProductDisplay() {
        if (!isAdded() || getActivity() == null) return;

        getActivity().runOnUiThread(() -> {
            List<Product> sortedFoodList = new ArrayList<>(foodList);
            List<Product> sortedNonFoodList = new ArrayList<>(nonFoodList);

            Collections.sort(sortedFoodList, (p1, p2) -> {
                if (p1.getPostedAt() == null || p2.getPostedAt() == null) return 0;
                return p2.getPostedAt().compareTo(p1.getPostedAt());
            });

            Collections.sort(sortedNonFoodList, (p1, p2) -> {
                if (p1.getPostedAt() == null || p2.getPostedAt() == null) return 0;
                return p2.getPostedAt().compareTo(p1.getPostedAt());
            });

            if (foodAdapter != null) {
                foodAdapter.updateList(sortedFoodList);
            }
            if (nonFoodAdapter != null) {
                nonFoodAdapter.updateList(sortedNonFoodList);
            }

            updateSectionVisibility(sortedFoodList, sortedNonFoodList);

            updateExpiringSection();
        });
    }

    private void setupSearch() {
        searchBar.addTextChangedListener(new TextWatcher() {
            private android.os.Handler searchHandler = new android.os.Handler();
            private Runnable searchRunnable;

            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void afterTextChanged(Editable s) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (searchRunnable != null) {
                    searchHandler.removeCallbacks(searchRunnable);
                }

                searchRunnable = () -> filterSearchAsync(s.toString());
                searchHandler.postDelayed(searchRunnable, 300);
            }
        });
    }

    private void filterSearchAsync(String query) {
        Thread searchThread = new Thread(() -> {
            try {
                List<Product> filteredFood = new ArrayList<>();
                List<Product> filteredNonFood = new ArrayList<>();
                List<Product> filteredExpiring = new ArrayList<>();

                String lowerQuery = query.toLowerCase().trim();

                if (!lowerQuery.isEmpty()) {
                    for (Product p : foodList) {
                        if (p.getTitle() != null && p.getTitle().toLowerCase().contains(lowerQuery)) {
                            filteredFood.add(p);
                        }
                    }

                    for (Product p : nonFoodList) {
                        if (p.getTitle() != null && p.getTitle().toLowerCase().contains(lowerQuery)) {
                            filteredNonFood.add(p);
                        }
                    }

                    for (Product p : expiringList) {
                        if (p.getTitle() != null && p.getTitle().toLowerCase().contains(lowerQuery)) {
                            filteredExpiring.add(p);
                        }
                    }
                } else {
                    filteredFood.addAll(foodList);
                    filteredNonFood.addAll(nonFoodList);
                    filteredExpiring.addAll(expiringList);
                }

                if (isAdded() && getActivity() != null) {
                    getActivity().runOnUiThread(() -> {
                        if (foodAdapter != null) {
                            foodAdapter.updateList(filteredFood);
                        }
                        if (nonFoodAdapter != null) {
                            nonFoodAdapter.updateList(filteredNonFood);
                        }
                        if (expiringAdapter != null) {
                            expiringAdapter.updateList(filteredExpiring);
                        }

                        View expiringSection = getView().findViewById(R.id.expiring_section);
                        if (expiringSection != null) {
                            if (lowerQuery.isEmpty()) {
                                expiringSection.setVisibility(expiringList.isEmpty() ? View.GONE : View.VISIBLE);
                            } else {
                                expiringSection.setVisibility(View.GONE);
                            }
                        }
                    });
                }
            } catch (Exception e) {
                Log.e(TAG, "Error in search filtering", e);
            }
        });

        searchThread.setDaemon(true);
        searchThread.start();
    }

    private boolean isExpiringSoon(Product product) {
        if (product.getExpirationDate() == null || product.getExpirationDate().isEmpty()) {
            return false;
        }

        try {
            SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
            Date expirationDate = sdf.parse(product.getExpirationDate());
            if (expirationDate == null) return false;

            Date currentDate = new Date();
            long diffInMillis = expirationDate.getTime() - currentDate.getTime();
            long diffInDays = diffInMillis / (1000 * 60 * 60 * 24);

            return diffInDays <= 3 && diffInDays >= 0;
        } catch (ParseException e) {
            Log.e(TAG, "Error parsing expiration date: " + product.getExpirationDate(), e);
            return false;
        }
    }

    private void setupChips() {
        btnAll.setOnClickListener(v -> {
            foodAdapter.updateList(foodList);
            nonFoodAdapter.updateList(nonFoodList);
            updateExpiringSection();

            btnAll.setBackgroundTintList(getResources().getColorStateList(R.color.eco_primary));
            btnAll.setTextColor(getResources().getColor(R.color.white));

            btnFood.setBackgroundTintList(null);
            btnFood.setTextColor(getResources().getColor(R.color.white));

            btnNonFood.setBackgroundTintList(null);
            btnNonFood.setTextColor(getResources().getColor(R.color.white));
        });

        btnFood.setOnClickListener(v -> {
            foodAdapter.updateList(foodList);
            nonFoodAdapter.updateList(new ArrayList<>());
            updateExpiringSection("food");

            btnFood.setBackgroundTintList(getResources().getColorStateList(R.color.eco_primary));
            btnFood.setTextColor(getResources().getColor(R.color.white));

            btnAll.setBackgroundTintList(null);
            btnAll.setTextColor(getResources().getColor(R.color.white));

            btnNonFood.setBackgroundTintList(null);
            btnNonFood.setTextColor(getResources().getColor(R.color.white));
        });

        btnNonFood.setOnClickListener(v -> {
            nonFoodAdapter.updateList(nonFoodList);
            foodAdapter.updateList(new ArrayList<>());
            updateExpiringSection("nonfood");

            btnNonFood.setBackgroundTintList(getResources().getColorStateList(R.color.eco_primary));
            btnNonFood.setTextColor(getResources().getColor(R.color.white));

            btnAll.setBackgroundTintList(null);
            btnAll.setTextColor(getResources().getColor(R.color.white));

            btnFood.setBackgroundTintList(null);
            btnFood.setTextColor(getResources().getColor(R.color.white));
        });
    }

    private void updateExpiringSection() {
        expiringList.clear();

        for (Product product : fullProductList) {
            if (product.isAvailable() && isExpiringSoon(product)) {
                expiringList.add(product);
            }
        }

        Collections.sort(expiringList, (p1, p2) -> {
            if (p1.getExpirationDate() == null) return 1;
            if (p2.getExpirationDate() == null) return -1;

            try {
                SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
                Date date1 = sdf.parse(p1.getExpirationDate());
                Date date2 = sdf.parse(p2.getExpirationDate());

                if (date1 == null || date2 == null) return 0;
                return date1.compareTo(date2);
            } catch (ParseException e) {
                return 0;
            }
        });

        if (expiringAdapter != null) {
            expiringAdapter.updateList(expiringList);
        }

        View expiringSection = getView().findViewById(R.id.expiring_section);
        if (expiringSection != null) {
            if (expiringList.isEmpty()) {
                expiringSection.setVisibility(View.GONE);
            } else {
                expiringSection.setVisibility(View.VISIBLE);
            }
        }

        Log.d(TAG, "Found " + expiringList.size() + " available products expiring soon");
    }

    private void updateExpiringSection(String type) {
        expiringList.clear();

        if (type.equals("food")) {
            for (Product product : foodList) {
                if (product.isAvailable() && isExpiringSoon(product)) {
                    expiringList.add(product);
                }
            }
        } else if (type.equals("nonfood")) {
            for (Product product : nonFoodList) {
                if (product.isAvailable() && isExpiringSoon(product)) {
                    expiringList.add(product);
                }
            }
        }

        Collections.sort(expiringList, (p1, p2) -> {
            if (p1.getExpirationDate() == null) return 1;
            if (p2.getExpirationDate() == null) return -1;

            try {
                SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
                Date date1 = sdf.parse(p1.getExpirationDate());
                Date date2 = sdf.parse(p2.getExpirationDate());

                if (date1 == null || date2 == null) return 0;
                return date1.compareTo(date2);
            } catch (ParseException e) {
                return 0;
            }
        });

        if (expiringAdapter != null) {
            expiringAdapter.updateList(expiringList);
        }

        View expiringSection = getView().findViewById(R.id.expiring_section);
        if (expiringSection != null) {
            if (expiringList.isEmpty()) {
                expiringSection.setVisibility(View.GONE);
            } else {
                expiringSection.setVisibility(View.VISIBLE);
            }
        }

        Log.d(TAG, "Found " + expiringList.size() + " available products expiring soon");
    }

    private void loadProducts() {
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        String currentUserId = FirebaseAuth.getInstance().getCurrentUser().getUid();

        View rootView = getView();
        if (rootView != null) {
            View loadingIndicator = rootView.findViewById(R.id.loading_indicator);
            if (loadingIndicator != null) {
                loadingIndicator.setVisibility(View.VISIBLE);
            }
        }

        Log.d(TAG, "Loading available products fast...");

        db.collection("products")
                .whereEqualTo("available", true)
                .limit(30)
                .get()
                .addOnSuccessListener(productSnapshot -> {
                    Log.d(TAG, "Found " + productSnapshot.size() + " products with 'available' field");
                    if (productSnapshot.isEmpty()) {
                        tryAlternativeAvailableField(currentUserId);
                    } else {
                        processProductsAsync(productSnapshot, currentUserId);
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error with 'available' field, trying alternative", e);
                    tryAlternativeAvailableField(currentUserId);
                });
    }

    private void tryAlternativeAvailableField(String currentUserId) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();

        Log.d(TAG, "Trying 'isAvailable' field...");

        db.collection("products")
                .whereEqualTo("isAvailable", true)
                .limit(30)
                .get()
                .addOnSuccessListener(productSnapshot -> {
                    Log.d(TAG, "Found " + productSnapshot.size() + " products with 'isAvailable' field");
                    if (productSnapshot.isEmpty()) {
                        loadAllAndFilterFast(currentUserId);
                    } else {
                        processProductsAsync(productSnapshot, currentUserId);
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error with 'isAvailable' field, loading all", e);
                    loadAllAndFilterFast(currentUserId);
                });
    }

    private void loadAllAndFilterFast(String currentUserId) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();

        Log.d(TAG, "Loading all products and filtering for available ones...");

        db.collection("products")
                .limit(50)
                .get()
                .addOnSuccessListener(productSnapshot -> {
                    Log.d(TAG, "Loaded " + productSnapshot.size() + " products for filtering");
                    processProductsAsync(productSnapshot, currentUserId);
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error loading products", e);
                    if (isAdded() && getActivity() != null) {
                        getActivity().runOnUiThread(() -> {
                            hideLoadingIndicator();
                            Toast.makeText(requireContext(), "Eroare la încărcarea produselor", Toast.LENGTH_SHORT).show();
                        });
                    }
                });
    }

    private void processProductsAsync(com.google.firebase.firestore.QuerySnapshot productSnapshot, String currentUserId) {
        Thread processingThread = new Thread(() -> {
            try {
                processProductsOptimized(productSnapshot, currentUserId);
            } catch (Exception e) {
                Log.e(TAG, "Error in async processing", e);
                if (isAdded() && getActivity() != null) {
                    getActivity().runOnUiThread(() -> {
                        hideLoadingIndicator();

                    });
                }
            }
        });
        processingThread.setDaemon(true);
        processingThread.start();
    }

    private void processProductsOptimized(com.google.firebase.firestore.QuerySnapshot productSnapshot, String currentUserId) {
        List<Product> tempFoodList = new ArrayList<>();
        List<Product> tempNonFoodList = new ArrayList<>();
        List<Product> tempFullList = new ArrayList<>();

        int totalProducts = 0;
        int addedProducts = 0;
        int skippedOwn = 0;
        int skippedUnavailable = 0;

        for (com.google.firebase.firestore.QueryDocumentSnapshot doc : productSnapshot) {
            totalProducts++;
            try {
                Product p = doc.toObject(Product.class);
                if (p == null) continue;

                p.setId(doc.getId());

                if (p.getUserId() != null && p.getUserId().equals(currentUserId)) {
                    skippedOwn++;
                    continue;
                }

                Boolean isAvailable = p.isAvailable();
                if (isAvailable == null) {
                    Boolean docAvailable = doc.getBoolean("available");
                    if (docAvailable == null) {
                        docAvailable = doc.getBoolean("isAvailable");
                    }
                    isAvailable = docAvailable != null ? docAvailable : true;
                }

                if (!isAvailable) {
                    skippedUnavailable++;
                    continue;
                }

                tempFullList.add(p);
                categorizeProduct(p, tempFoodList, tempNonFoodList);
                addedProducts++;

            } catch (Exception e) {
                Log.e(TAG, "Error processing product " + doc.getId(), e);
            }
        }

        Log.d(TAG, "Processed " + totalProducts + " products: " + addedProducts + " added, " +
                skippedOwn + " own, " + skippedUnavailable + " unavailable");

        if (isAdded() && getActivity() != null) {
            getActivity().runOnUiThread(() -> {
                finalizeProductLoadingOptimized(tempFoodList, tempNonFoodList, tempFullList);
            });
        }
    }

    private boolean isProductAvailableQuick(Product p) {

        return p.isAvailable();
    }

    private void categorizeProduct(Product p, List<Product> tempFoodList, List<Product> tempNonFoodList) {
        String categoryType = p.getCategoryType();

        if (categoryType != null) {
            String cat = categoryType.toLowerCase().trim();
            if (cat.equals("food")) {
                tempFoodList.add(p);
                return;
            } else if (cat.equals("nonfood") || cat.equals("non-food")) {
                tempNonFoodList.add(p);
                return;
            }
        }

        String category = p.getCategory();
        if (category != null) {
            String cat = category.toLowerCase().trim();
            if (cat.equals("food")) {
                tempFoodList.add(p);
                return;
            } else if (cat.equals("nonfood") || cat.equals("non-food")) {
                tempNonFoodList.add(p);
                return;
            }
        }

        tempNonFoodList.add(p);
    }

    private void updateAdapters() {
        if (isAdded() && getActivity() != null) {
            getActivity().runOnUiThread(() -> {
                try {
                    Log.d(TAG, "updateAdapters() - method deprecated, using direct updates");
                } catch (Exception e) {
                    Log.e(TAG, "Error updating adapters", e);
                }
            });
        } else {
            Log.e("HomeFragment", "Fragment is no longer attached to activity");
        }
    }

    private void updateSectionVisibilityOptimized() {
        View rootView = getView();
        if (rootView == null) return;

        boolean hasFoodProducts = !foodList.isEmpty();
        boolean hasNonFoodProducts = !nonFoodList.isEmpty();
        boolean hasAnyProducts = hasFoodProducts || hasNonFoodProducts;


        View foodSection = rootView.findViewById(R.id.food_section);
        if (foodSection != null) {
            foodSection.setVisibility(hasFoodProducts ? View.VISIBLE : View.GONE);
        }

        View nonFoodSection = rootView.findViewById(R.id.non_food_section);
        if (nonFoodSection != null) {
            nonFoodSection.setVisibility(hasNonFoodProducts ? View.VISIBLE : View.GONE);
        }

        View noResultsMessage = rootView.findViewById(R.id.no_results_message);
        if (noResultsMessage != null) {
            noResultsMessage.setVisibility(hasAnyProducts ? View.GONE : View.VISIBLE);
        }
    }

    private void updateExpiringSectionOptimized() {
        List<Product> tempExpiringList = new ArrayList<>();

        for (Product product : fullProductList) {
            if (product.getExpirationDate() != null &&
                    !product.getExpirationDate().isEmpty() &&
                    product.isAvailable()) {

                if (isExpiringSoonQuick(product)) {
                    tempExpiringList.add(product);
                }
            }
        }

        if (tempExpiringList.size() > 1) {
            Collections.sort(tempExpiringList, (p1, p2) -> {
                if (p1.getExpirationDate() == null) return 1;
                if (p2.getExpirationDate() == null) return -1;

                try {
                    SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
                    Date date1 = sdf.parse(p1.getExpirationDate());
                    Date date2 = sdf.parse(p2.getExpirationDate());

                    if (date1 == null || date2 == null) return 0;
                    return date1.compareTo(date2);
                } catch (ParseException e) {
                    return 0;
                }
            });
        }

        if (isAdded() && getActivity() != null) {
            getActivity().runOnUiThread(() -> {
                expiringList.clear();
                expiringList.addAll(tempExpiringList);

                if (expiringAdapter != null) {
                    expiringAdapter.updateList(new ArrayList<>(expiringList));
                }

                View expiringSection = getView().findViewById(R.id.expiring_section);
                if (expiringSection != null) {
                    expiringSection.setVisibility(expiringList.isEmpty() ? View.GONE : View.VISIBLE);
                }

                Log.d(TAG, "Found " + expiringList.size() + " available products expiring soon");
            });
        }
    }

    private boolean isExpiringSoonQuick(Product product) {
        String expirationDate = product.getExpirationDate();
        if (expirationDate == null || expirationDate.isEmpty()) {
            return false;
        }

        try {
            SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
            Date expDate = sdf.parse(expirationDate);
            if (expDate == null) return false;

            Date currentDate = new Date();
            long diffInMillis = expDate.getTime() - currentDate.getTime();
            long diffInDays = diffInMillis / (1000 * 60 * 60 * 24);

            return diffInDays <= 3 && diffInDays >= 0;
        } catch (ParseException e) {
            return false;
        }
    }

    private void finalizeProductLoadingOptimized(List<Product> tempFoodList, List<Product> tempNonFoodList, List<Product> tempFullList) {
        if (!isAdded() || getActivity() == null) return;

        try {
            foodList.clear();
            nonFoodList.clear();
            fullProductList.clear();

            foodList.addAll(tempFoodList);
            nonFoodList.addAll(tempNonFoodList);
            fullProductList.addAll(tempFullList);

            if (foodAdapter != null) {
                foodAdapter.updateList(new ArrayList<>(foodList));
            }
            if (nonFoodAdapter != null) {
                nonFoodAdapter.updateList(new ArrayList<>(nonFoodList));
            }

            updateSectionVisibilityOptimized();

            new Thread(() -> updateExpiringSectionOptimized()).start();

            hideLoadingIndicator();

            Log.d(TAG, "UI updated - Food: " + foodList.size() + ", Non-food: " + nonFoodList.size());

        } catch (Exception e) {
            Log.e(TAG, "Error in finalizeProductLoadingOptimized", e);
            hideLoadingIndicator();
        }
    }

    private void hideLoadingIndicator() {
        View fragmentView = getView();
        if (fragmentView != null) {
            View loadingIndicator = fragmentView.findViewById(R.id.loading_indicator);
            if (loadingIndicator != null) {
                loadingIndicator.setVisibility(View.GONE);
            }
        }
    }

    public void refreshData() {
        Log.d(TAG, "Manual refresh requested");
        foodList.clear();
        nonFoodList.clear();
        fullProductList.clear();

        updateAdapters();

        loadProducts();
    }

    @Override
    public void onResume() {
        super.onResume();
        BadgeManager.getInstance(requireContext()).incrementDailyStreak();
        testFirestoreConnection();
    }

    private void testFirestoreConnection() {
        Log.d(TAG, "Testing Firestore connection...");
        FirebaseFirestore db = FirebaseFirestore.getInstance();

        db.collection("products").limit(1).get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    Log.d(TAG, "Firestore connection successful. Found " + queryDocumentSnapshots.size() + " products in test query");
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Firestore connection failed: " + e.getMessage(), e);
                });
    }

    private void requestLocationPermission() {
        if (ActivityCompat.checkSelfPermission(getContext(), Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(requireActivity(),
                    new String[]{Manifest.permission.ACCESS_FINE_LOCATION}, 1001);
        } else {
            fetchUserLocation();
        }
    }

    private void requestLocationPermissionAsync() {
        Thread locationThread = new Thread(() -> {
            if (isAdded() && getActivity() != null) {
                getActivity().runOnUiThread(() -> requestLocationPermission());
            }
        });
        locationThread.setDaemon(true);
        locationThread.start();
    }
    
    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.POST_NOTIFICATIONS) != 
                                                PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(requireActivity(), 
                    new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1002);
            }
        }
    }
    
    private void subscribeToTopics() {
        FirebaseMessaging.getInstance().subscribeToTopic("all_users")
            .addOnCompleteListener(task -> {
                String msg = task.isSuccessful() ? "Subscribed to notifications" : "Subscribe failed";
                Log.d("FCM", msg);
            });
        FirebaseMessaging.getInstance().subscribeToTopic("location_bucharest");
    }
    
    public void subscribeToProductCategory(String category) {
        String formattedCategory = category.toLowerCase().replace(" ", "_");
        FirebaseMessaging.getInstance().subscribeToTopic("category_" + formattedCategory)
            .addOnCompleteListener(task -> {
                if (task.isSuccessful()) {
                    Log.d("FCM", "Subscribed to category: " + category);
                }
            });
    }

    private void fetchUserLocation() {
        FusedLocationProviderClient client = LocationServices.getFusedLocationProviderClient(requireActivity());

        if (ActivityCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {

            return;
        }

        client.getLastLocation().addOnSuccessListener(location -> {
            if (location != null) {
                userLatitude = location.getLatitude();
                userLongitude = location.getLongitude();

                if (foodAdapter != null) {
                    foodAdapter.setUserLocation(userLatitude, userLongitude);
                }
                if (nonFoodAdapter != null) {
                    nonFoodAdapter.setUserLocation(userLatitude, userLongitude);
                }
                if (expiringAdapter != null) {
                    expiringAdapter.setUserLocation(userLatitude, userLongitude);
                }

                if (isAdded()) {
                    Geocoder geocoder = new Geocoder(requireContext(), Locale.getDefault());

                }
            }
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        foodAdapter = null;
        nonFoodAdapter = null;
        expiringAdapter = null;

        if (foodList != null) foodList.clear();
        if (nonFoodList != null) nonFoodList.clear();
        if (fullProductList != null) fullProductList.clear();
        if (expiringList != null) expiringList.clear();
    }

    @Override
    public void onPause() {
        super.onPause();
        System.gc();
    }
}