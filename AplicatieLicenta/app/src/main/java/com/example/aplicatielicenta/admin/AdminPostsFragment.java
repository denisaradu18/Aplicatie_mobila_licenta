package com.example.aplicatielicenta.admin;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;
import android.widget.CompoundButton;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.aplicatielicenta.R;
import com.example.aplicatielicenta.admin.AdminProductAdapter;
import com.example.aplicatielicenta.databinding.FragmentAdminPostsBinding;
import com.example.aplicatielicenta.models.Product;
import com.example.aplicatielicenta.product.ProductDetailActivity;
import com.google.android.material.chip.ChipGroup;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class AdminPostsFragment extends Fragment {

    private FragmentAdminPostsBinding binding;
    private FirebaseFirestore db;
    private AdminProductAdapter adapter;
    private List<Product> productList;
    private List<Product> originalProductList;
    private boolean showActive = true;
    private boolean showInactive = true;
    private Set<String> selectedCategories = new HashSet<>();
    private Set<String> selectedMainCategories = new HashSet<>();
    private String currentQuery = "";
    private String sortBy = "newest";

    public AdminPostsFragment() {}

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentAdminPostsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        Log.d("AdminPostsFragment", "Fragment view created");

        try {
            db = FirebaseFirestore.getInstance();
            Log.d("AdminPostsFragment", "Firebase initialized successfully");
        } catch (Exception e) {
            Log.e("AdminPostsFragment", "Error initializing Firebase: " + e.getMessage(), e);
            Toast.makeText(requireContext(), "Failed to initialize Firebase", Toast.LENGTH_LONG).show();
        }
        productList = new ArrayList<>();
        originalProductList = new ArrayList<>();
        setupRecyclerView();
        setupSearch();
        setupSwipeRefresh();
        setupFilterPanel();
        setupTouchInterceptor();
        binding.chipActive.setChecked(true);
        binding.chipInactive.setChecked(true);
        loadProducts();
    }

    private void setupTouchInterceptor() {
        binding.recyclerViewPosts.setOnTouchListener((v, event) -> {
            if (event.getAction() == MotionEvent.ACTION_DOWN &&
                    binding.filterScroll.getVisibility() == View.VISIBLE) {
                binding.filterScroll.setVisibility(View.GONE);
                binding.btnFilter.animate().rotation(0).setDuration(300).start();
                return true;
            }
            return false;
        });

        binding.swipeRefreshPosts.setOnTouchListener((v, event) -> {
            if (event.getAction() == MotionEvent.ACTION_DOWN &&
                    binding.filterScroll.getVisibility() == View.VISIBLE) {
                binding.filterScroll.setVisibility(View.GONE);
                binding.btnFilter.animate().rotation(0).setDuration(300).start();
                return true;
            }
            return false;
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        Log.d("AdminPostsFragment", "Fragment resumed, refreshing data");

        if (adapter != null && !originalProductList.isEmpty()) {
            adapter.notifyDataSetChanged();
        }

        checkFilterVisibility();
    }

    private void checkFilterVisibility() {
        if (binding != null && binding.filterScroll != null) {
            boolean shouldBeVisible = binding.filterScroll.getVisibility() == View.VISIBLE;
            if (shouldBeVisible) {
                Log.d("AdminPostsFragment", "Forcing filter panel visibility");
                binding.filterScroll.setVisibility(View.VISIBLE);
                binding.btnFilter.setRotation(180);
            }
        }
    }

    private void setupRecyclerView() {
        adapter = new AdminProductAdapter(requireContext(), productList);

        LinearLayoutManager layoutManager = new LinearLayoutManager(getContext());
        binding.recyclerViewPosts.setLayoutManager(layoutManager);
        binding.recyclerViewPosts.setAdapter(adapter);
        binding.recyclerViewPosts.setVisibility(View.VISIBLE);
        binding.recyclerViewPosts.setHasFixedSize(true);
        Log.d("AdminPostsFragment", "RecyclerView setup complete");

        binding.recyclerViewPosts.addOnItemTouchListener(new RecyclerItemClickListener(getContext(),
                binding.recyclerViewPosts, new RecyclerItemClickListener.OnItemClickListener() {
            @Override
            public void onItemClick(View view, int position) {
                if (position >= 0 && position < productList.size()) {
                    Product product = productList.get(position);
                    Intent intent = new Intent(getActivity(), ProductDetailActivity.class);
                    intent.putExtra("PRODUCT_ID", product.getId());
                    startActivity(intent);
                }
            }

            @Override
            public void onLongItemClick(View view, int position) {
            }
        }));
    }

    private void setupFilterPanel() {
        binding.filterContainer.setVisibility(View.GONE);

        binding.btnFilter.setOnClickListener(v -> {
            boolean isVisible = binding.filterScroll.getVisibility() == View.VISIBLE;
            binding.filterScroll.setVisibility(isVisible ? View.GONE : View.VISIBLE);

            binding.btnFilter.animate()
                    .rotation(isVisible ? 0 : 180)
                    .setDuration(300)
                    .start();

            Log.d("AdminPostsFragment", "Filter button clicked - Filter visibility now: " +
                    (isVisible ? "GONE" : "VISIBLE"));

            if (!isVisible) {
                binding.filterScroll.bringToFront();
                binding.filterScroll.requestLayout();
                binding.swipeRefreshPosts.invalidate();
            }

            if (getActivity() != null && getActivity().getCurrentFocus() != null) {
                android.view.inputmethod.InputMethodManager imm = (android.view.inputmethod.InputMethodManager)
                        getActivity().getSystemService(android.content.Context.INPUT_METHOD_SERVICE);
                imm.hideSoftInputFromWindow(getActivity().getCurrentFocus().getWindowToken(), 0);
            }
        });

        setupStatusChips();
        setupSortChips();
        setupCategoryChips();

        binding.filterScroll.setVisibility(View.GONE);
    }

    private void setupStatusChips() {
        binding.chipActive.setOnCheckedChangeListener((buttonView, isChecked) -> {
            showActive = isChecked;
            applyFilters();
            Log.d("AdminPostsFragment", "Active filter: " + isChecked);
        });

        binding.chipInactive.setOnCheckedChangeListener((buttonView, isChecked) -> {
            showInactive = isChecked;
            applyFilters();
            Log.d("AdminPostsFragment", "Inactive filter: " + isChecked);
        });

        binding.chipActive.setChecked(true);
        binding.chipInactive.setChecked(true);
    }

    private void setupSortChips() {
        binding.chipGroupSort.setOnCheckedChangeListener((group, checkedId) -> {
            if (checkedId == R.id.chip_newest) {
                sortBy = "newest";
                Log.d("AdminPostsFragment", "Sort by: newest");
            } else if (checkedId == R.id.chip_oldest) {
                sortBy = "oldest";
                Log.d("AdminPostsFragment", "Sort by: oldest");
            } else if (checkedId == R.id.chip_reported) {
                sortBy = "reported";
                Log.d("AdminPostsFragment", "Sort by: reported");
            }
            applyFilters();
        });
        binding.chipNewest.setChecked(true);
    }

    private void setupCategoryChips() {
        binding.chipFood.setOnCheckedChangeListener((buttonView, isChecked) -> {
            updateCategoryFilter("food", isChecked);
            Log.d("AdminPostsFragment", "Food filter: " + isChecked);
            applyFilters();
        });

        binding.chipNonFood.setOnCheckedChangeListener((buttonView, isChecked) -> {
            updateCategoryFilter("non-food", isChecked);
            Log.d("AdminPostsFragment", "Non-Food filter: " + isChecked);
            applyFilters();
        });

        binding.chipFood.setChecked(true);
        binding.chipNonFood.setChecked(true);
    }

    private void updateCategoryFilter(String category, boolean isSelected) {
        if (isSelected) {
            selectedCategories.add(category.toLowerCase());
        } else {
            selectedCategories.remove(category.toLowerCase());
        }
    }

    private void setupSearch() {
        binding.searchReports.setOnQueryTextListener(new androidx.appcompat.widget.SearchView.OnQueryTextListener() {
            @Override
            public boolean onQueryTextSubmit(String query) {
                currentQuery = query.toLowerCase();
                applyFilters();
                return true;
            }

            @Override
            public boolean onQueryTextChange(String newText) {
                currentQuery = newText.toLowerCase();
                applyFilters();
                return true;
            }
        });

        View searchPlate = binding.searchReports.findViewById(androidx.appcompat.R.id.search_src_text);
        if (searchPlate != null && searchPlate instanceof android.widget.TextView) {
            android.widget.TextView searchText = (android.widget.TextView) searchPlate;
            searchText.setTextColor(getContext().getColor(R.color.eco_secondary));
            searchText.setHintTextColor(getContext().getColor(R.color.eco_secondary));
        }
    }

    private void setupSwipeRefresh() {
        binding.swipeRefreshPosts.setOnRefreshListener(this::loadProducts);
    }

    private void loadProducts() {
        binding.progressBarPosts.setVisibility(View.VISIBLE);
        productList.clear();
        originalProductList.clear();
        Toast.makeText(getContext(), "Loading products...", Toast.LENGTH_SHORT).show();
        Log.d("AdminPostsFragment", "Starting to load products from Firebase");

        db.collection("products")
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    binding.progressBarPosts.setVisibility(View.GONE);
                    binding.swipeRefreshPosts.setRefreshing(false);

                    Log.d("AdminPostsFragment", "Firebase query succeeded, found " +
                            queryDocumentSnapshots.size() + " products");

                    for (QueryDocumentSnapshot doc : queryDocumentSnapshots) {
                        try {
                            Product product = doc.toObject(Product.class);
                            product.setId(doc.getId());
                            originalProductList.add(product);
                            Log.d("AdminPostsFragment", "Added product: " + product.getTitle());
                        } catch (Exception e) {
                            Log.e("AdminPostsFragment", "Error parsing product: " + e.getMessage(), e);
                        }
                    }

                    if (originalProductList.isEmpty()) {
                        addTestProduct();
                        Toast.makeText(getContext(), "No products found in database, showing sample data", Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(getContext(), "Loaded " + originalProductList.size() +
                                " products", Toast.LENGTH_SHORT).show();
                    }

                    applyFilters();
                    updateStats();
                    adapter.notifyDataSetChanged();
                    Log.d("AdminPostsFragment", "Adapter notified of data change");
                })
                .addOnFailureListener(e -> {
                    binding.progressBarPosts.setVisibility(View.GONE);
                    binding.swipeRefreshPosts.setRefreshing(false);
                    Log.e("AdminPostsFragment", "Failed to load products: " + e.getMessage(), e);
                    Toast.makeText(getContext(), "Failed to load products: " + e.getMessage(),
                            Toast.LENGTH_SHORT).show();
                });
    }

    private void addTestProduct() {
        Product testProduct1 = new Product();
        testProduct1.setId("test123");
        testProduct1.setTitle("TEST ACTIVE PRODUCT");
        testProduct1.setDescription("This is an active test product");
        testProduct1.setUsername("Test User");
        testProduct1.setCategory("Food");
        testProduct1.setIsAvailable(true);
        originalProductList.add(testProduct1);

        Product testProduct2 = new Product();
        testProduct2.setId("test456");
        testProduct2.setTitle("TEST INACTIVE PRODUCT");
        testProduct2.setDescription("This is an inactive test product");
        testProduct2.setUsername("Another User");
        testProduct2.setCategory("Non-Food");
        testProduct2.setIsAvailable(false);
        originalProductList.add(testProduct2);

        Product testProduct3 = new Product();
        testProduct3.setId("test789");
        testProduct3.setTitle("TEST REPORTED PRODUCT");
        testProduct3.setDescription("This product has reports");
        testProduct3.setUsername("Report User");
        testProduct3.setCategory("Food");
        testProduct3.setIsAvailable(true);
        originalProductList.add(testProduct3);

        Log.d("AdminPostsFragment", "Added " + originalProductList.size() + " TEST products to verify adapter");
    }

    private void applyFilters() {
        if (originalProductList == null || originalProductList.isEmpty()) {
            Log.w("AdminPostsFragment", "Cannot apply filters - list is empty");
            return;
        }

        Log.d("AdminPostsFragment", "Applying filters to " + originalProductList.size() + " products" +
                " [Active: " + showActive +
                ", Inactive: " + showInactive +
                ", Categories: " + selectedCategories +
                ", Query: " + currentQuery +
                ", SortBy: " + sortBy + "]");

        List<Product> filteredList = new ArrayList<>();

        try {
            for (Product product : originalProductList) {
                try {
                    if (product == null) {
                        Log.e("AdminPostsFragment", "Null product found in list");
                        continue;
                    }
                    boolean statusMatch = (showActive && product.isAvailable()) ||
                            (showInactive && !product.isAvailable());
                    boolean categoryMatch = true;

                    if (!selectedCategories.isEmpty()) {
                        categoryMatch = false;
                        String categoryType = product.getCategoryType();
                        String category = product.getCategory();

                        if (categoryType != null && selectedCategories.contains(categoryType.toLowerCase())) {
                            categoryMatch = true;
                        } else if (category != null && selectedCategories.contains(category.toLowerCase())) {
                            categoryMatch = true;
                        }

                        if (selectedCategories.contains("food") &&
                                (("food".equalsIgnoreCase(categoryType)) ||
                                        ("food".equalsIgnoreCase(category)))) {
                            categoryMatch = true;
                        } else if (selectedCategories.contains("non-food") &&
                                (("non-food".equalsIgnoreCase(categoryType)) ||
                                        ("nonfood".equalsIgnoreCase(categoryType)) ||
                                        ("non-food".equalsIgnoreCase(category)) ||
                                        ("nonfood".equalsIgnoreCase(category)))) {
                            categoryMatch = true;
                        }
                    }

                    boolean queryMatch = currentQuery.isEmpty() ||
                            (product.getTitle() != null && product.getTitle().toLowerCase().contains(currentQuery)) ||
                            (product.getDescription() != null && product.getDescription().toLowerCase().contains(currentQuery)) ||
                            (product.getUsername() != null && product.getUsername().toLowerCase().contains(currentQuery));

                    if (statusMatch && categoryMatch && queryMatch) {
                        filteredList.add(product);
                    }
                } catch (Exception e) {
                    Log.e("AdminPostsFragment", "Error filtering product: " + e.getMessage(), e);
                }
            }

            try {
                if (sortBy.equals("newest")) {
                    filteredList.sort((p1, p2) -> {
                        try {
                            Timestamp t1 = p1.getPostedAt();
                            Timestamp t2 = p2.getPostedAt();
                            if (t1 == null) return 1;
                            if (t2 == null) return -1;
                            return t2.compareTo(t1);
                        } catch (Exception e) {
                            Log.e("AdminPostsFragment", "Error comparing timestamps", e);
                            return 0;
                        }
                    });
                } else if (sortBy.equals("oldest")) {
                    filteredList.sort((p1, p2) -> {
                        try {
                            Timestamp t1 = p1.getPostedAt();
                            Timestamp t2 = p2.getPostedAt();
                            if (t1 == null) return -1;
                            if (t2 == null) return 1;
                            return t1.compareTo(t2);
                        } catch (Exception e) {
                            Log.e("AdminPostsFragment", "Error comparing timestamps", e);
                            return 0;
                        }
                    });
                }
            } catch (Exception e) {
                Log.e("AdminPostsFragment", "Error sorting products: " + e.getMessage(), e);
            }

            Log.d("AdminPostsFragment", "Filter applied, " + filteredList.size() +
                    " products match current filters");

            productList.clear();
            productList.addAll(filteredList);
            adapter.updateList(filteredList);
            Log.d("AdminPostsFragment", "Adapter updated with filtered list of size: " + filteredList.size());

            if (adapter != null) {
                adapter.notifyDataSetChanged();
            }

            updateStats();

        } catch (Exception e) {
            Log.e("AdminPostsFragment", "Error applying filters: " + e.getMessage(), e);
            Toast.makeText(getContext(), "Error filtering products", Toast.LENGTH_SHORT).show();
        }
    }

    private void updateStats() {
        int total = originalProductList.size();
        int active = 0, inactive = 0;

        for (Product product : originalProductList) {
            if (product.isAvailable()) {
                active++;
            } else {
                inactive++;
            }
        }

        binding.textTotalPosts.setText("Total: " + total);
        binding.textActivePosts.setText("Active: " + active);
        binding.textInactivePosts.setText("Inactive: " + inactive);
        Log.d("AdminPostsFragment", "Stats updated - Total: " + total + ", Active: " + active + ", Inactive: " + inactive);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
