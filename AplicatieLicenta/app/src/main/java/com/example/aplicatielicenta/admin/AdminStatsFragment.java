package com.example.aplicatielicenta.admin;
import android.graphics.Color;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.example.aplicatielicenta.R;
import com.example.aplicatielicenta.models.Product;
import com.github.mikephil.charting.charts.BarChart;
import com.github.mikephil.charting.charts.LineChart;
import com.github.mikephil.charting.charts.PieChart;
import com.github.mikephil.charting.components.XAxis;
import com.github.mikephil.charting.components.YAxis;
import com.github.mikephil.charting.data.BarData;
import com.github.mikephil.charting.data.BarDataSet;
import com.github.mikephil.charting.data.BarEntry;
import com.github.mikephil.charting.data.Entry;
import com.github.mikephil.charting.data.LineData;
import com.github.mikephil.charting.data.LineDataSet;
import com.github.mikephil.charting.data.PieData;
import com.github.mikephil.charting.data.PieDataSet;
import com.github.mikephil.charting.data.PieEntry;
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter;
import com.github.mikephil.charting.formatter.PercentFormatter;
import com.github.mikephil.charting.interfaces.datasets.IBarDataSet;
import com.github.mikephil.charting.utils.ColorTemplate;
import com.google.android.material.tabs.TabLayout;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

public class AdminStatsFragment extends Fragment {

    private FirebaseFirestore db;

    private TextView totalUsersText, adminUsersText, activeUsersText;
    private PieChart userChart;

    private TextView totalProductsText, activeProductsText, reportsCountText;
    private BarChart productCategoriesChart;

    private LineChart activityChart;

    private TextView carbonSavedText, waterSavedText, energySavedText;
    private BarChart environmentalImpactChart;

    private TabLayout categoryTabs;
    private Spinner categoryFilterSpinner;
    private LinearLayout mainCategoriesView, subcategoriesView;
    private PieChart mainCategoriesChart;
    private BarChart subcategoriesChart, stackedCategoriesChart;
    private LinearLayout categoryTableRows;
    private Map<String, Integer> mainCategoryCounts = new HashMap<>();
    private Map<String, Map<String, Integer>> subcategoryCounts = new HashMap<>();
    private int totalProducts = 0;
    private List<String> allMainCategories = new ArrayList<>();
    private String currentSelectedCategory = "All";

    public AdminStatsFragment() {
    }

    private void acceptTransactionRequest(final String productId, final String transactionId, final android.content.Context context) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        
        db.runTransaction(transaction -> {
            DocumentReference txRef = db.collection("transactions").document(transactionId);
            DocumentSnapshot txSnap = transaction.get(txRef);
            String currentStatus = txSnap.getString("status");
            if (!"pending".equals(currentStatus)) {
                throw new FirebaseFirestoreException("Another user just accepted/completed this transaction.",
                        FirebaseFirestoreException.Code.ABORTED);
            }
            transaction.update(txRef, "status", "accepted");
            DocumentReference productRef = db.collection("products").document(productId);
            transaction.update(productRef, "isAvailable", false);

            return null;
        }).addOnSuccessListener(aVoid -> {
            db.collection("transactions")
                    .whereEqualTo("productId", productId)
                    .whereEqualTo("status", "pending")
                    .get()
                    .addOnSuccessListener(pendingSnap -> {
                        for (DocumentSnapshot doc : pendingSnap) {
                            if (!doc.getId().equals(transactionId)) {
                                doc.getReference().update("status", "declined");
                            }
                        }
                    });
        }).addOnFailureListener(e -> {
            new android.app.AlertDialog.Builder(context)
                .setTitle("Open transaction")
                .setMessage("This product was accepted by another user at the same time. Please refresh!")
                .setPositiveButton("OK", null)
                .show();
        });
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_admin_stats, container, false);
        return view;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        db = FirebaseFirestore.getInstance();
        initializeUIComponents(view);
        loadAllStats();
    }

    private void initializeUIComponents(View view) {
        totalUsersText = view.findViewById(R.id.text_total_users_count);
        adminUsersText = view.findViewById(R.id.text_admin_users_count);
        activeUsersText = view.findViewById(R.id.text_active_users_count);
        userChart = view.findViewById(R.id.chart_users);
        setupPieChart(userChart, "User Distribution");

        totalProductsText = view.findViewById(R.id.text_total_products);
        activeProductsText = view.findViewById(R.id.text_active_products);
        reportsCountText = view.findViewById(R.id.text_reports_count);
        productCategoriesChart = view.findViewById(R.id.chart_product_categories);
        setupBarChart(productCategoriesChart);

        activityChart = view.findViewById(R.id.chart_activity);
        setupLineChart(activityChart);

        carbonSavedText = view.findViewById(R.id.text_carbon_saved);
        waterSavedText = view.findViewById(R.id.text_water_saved);
        energySavedText = view.findViewById(R.id.text_energy_saved);
        environmentalImpactChart = view.findViewById(R.id.chart_environmental_impact);
        setupBarChart(environmentalImpactChart);
        categoryTabs = view.findViewById(R.id.category_tabs);
        categoryFilterSpinner = view.findViewById(R.id.spinner_category_filter);
        mainCategoriesView = view.findViewById(R.id.main_categories_view);
        subcategoriesView = view.findViewById(R.id.subcategories_view);
        mainCategoriesChart = view.findViewById(R.id.chart_main_categories);
        subcategoriesChart = view.findViewById(R.id.chart_subcategories);
        stackedCategoriesChart = view.findViewById(R.id.chart_stacked_categories);
        categoryTableRows = view.findViewById(R.id.category_table_rows);

        setupPieChart(mainCategoriesChart, "Product Distribution by Main Categories");
        setupBarChart(subcategoriesChart);
        setupBarChart(stackedCategoriesChart);
        setupCategoryTabs();
    }

    private void loadAllStats() {
        loadUserStats();
        loadProductStats();
        loadActivityStats();
        loadEnvironmentalStats();
    }

    private void loadUserStats() {
        db.collection("users").get().addOnCompleteListener(task -> {
            if (task.isSuccessful()) {
                int totalUsers = task.getResult().size();
                int adminUsers = 0;
                int bannedUsers = 0;

                for (QueryDocumentSnapshot doc : task.getResult()) {
                    Boolean isAdmin = doc.getBoolean("isAdmin");
                    Boolean isBanned = doc.getBoolean("isBanned");

                    if (isAdmin != null && isAdmin) {
                        adminUsers++;
                    }

                    if (isBanned != null && isBanned) {
                        bannedUsers++;
                    }
                }

                int activeUsers = totalUsers - bannedUsers;

                totalUsersText.setText(String.valueOf(totalUsers));
                adminUsersText.setText(String.valueOf(adminUsers));
                activeUsersText.setText(String.valueOf(activeUsers));

                updateUserPieChart(adminUsers, totalUsers - adminUsers - bannedUsers, bannedUsers);

            } else {
                Toast.makeText(getContext(), "Failed to load user statistics", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void updateUserPieChart(int adminCount, int regularCount, int bannedCount) {
        ArrayList<PieEntry> entries = new ArrayList<>();

        if (adminCount > 0) entries.add(new PieEntry(adminCount, "Admins"));
        if (regularCount > 0) entries.add(new PieEntry(regularCount, "Regular Users"));
        if (bannedCount > 0) entries.add(new PieEntry(bannedCount, "Banned Users"));

        PieDataSet dataSet = new PieDataSet(entries, "User Types");
        dataSet.setColors(ColorTemplate.MATERIAL_COLORS);
        dataSet.setValueTextColor(Color.WHITE);
        dataSet.setValueTextSize(12f);

        PieData data = new PieData(dataSet);
        userChart.setData(data);
        userChart.invalidate();
    }

    private void loadProductStats() {
        db.collection("products").get().addOnCompleteListener(task -> {
            if (task.isSuccessful()) {
                int totalProducts = task.getResult().size();
                int activeProducts = 0;
                Map<String, Integer> categoryMap = new HashMap<>();

                mainCategoryCounts.clear();
                subcategoryCounts.clear();
                this.totalProducts = totalProducts;

                for (QueryDocumentSnapshot doc : task.getResult()) {
                    Boolean isAvailable = doc.getBoolean("isAvailable");
                    if (isAvailable != null && isAvailable) {
                        activeProducts++;
                    }

                    String mainCategory = doc.getString("mainCategory");
                    String subcategory = doc.getString("subcategory");
                    String categoryType = doc.getString("categoryType");

                    String effectiveCategory = subcategory != null ? subcategory : mainCategory;
                    if (effectiveCategory != null) {
                        categoryMap.put(effectiveCategory, categoryMap.getOrDefault(effectiveCategory, 0) + 1);
                    }

                    processProductCategories(doc);
                }

                totalProductsText.setText(String.valueOf(totalProducts));
                activeProductsText.setText(String.valueOf(activeProducts));
                loadReportsCount();
                updateProductCategoriesChart(categoryMap);
                setupCategoryFilter();
                updateDetailedCategoryAnalysis();

            } else {
                Toast.makeText(getContext(), "Failed to load product statistics", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void processProductCategories(QueryDocumentSnapshot doc) {
        String mainCategory = doc.getString("mainCategory");
        String subcategory = doc.getString("subcategory");
        String categoryType = doc.getString("categoryType");
        if (mainCategory == null || mainCategory.isEmpty()) {
            mainCategory = categoryType != null ? categoryType : "Uncategorized";
        }

        if (subcategory == null || subcategory.isEmpty()) {
            subcategory = "Uncategorized";
        }
        mainCategoryCounts.put(mainCategory, mainCategoryCounts.getOrDefault(mainCategory, 0) + 1);

        if (!subcategoryCounts.containsKey(mainCategory)) {
            subcategoryCounts.put(mainCategory, new HashMap<>());
        }

        Map<String, Integer> subCatMap = subcategoryCounts.get(mainCategory);
        subCatMap.put(subcategory, subCatMap.getOrDefault(subcategory, 0) + 1);

        if (!allMainCategories.contains(mainCategory)) {
            allMainCategories.add(mainCategory);
        }
    }

    private void loadReportsCount() {
        db.collection("reports").get().addOnCompleteListener(task -> {
            if (task.isSuccessful()) {
                int reportsCount = task.getResult().size();
                reportsCountText.setText(String.valueOf(reportsCount));
            }
        });
    }

    private void updateProductCategoriesChart(Map<String, Integer> categoryCounts) {
        ArrayList<BarEntry> entries = new ArrayList<>();
        ArrayList<String> labels = new ArrayList<>();

        int i = 0;
        for (Map.Entry<String, Integer> entry : categoryCounts.entrySet()) {
            entries.add(new BarEntry(i, entry.getValue()));
            labels.add(entry.getKey());
            i++;
        }

        if (entries.isEmpty()) {
            entries.add(new BarEntry(0, 0));
            labels.add("No data");
        }

        BarDataSet dataSet = new BarDataSet(entries, "Product Categories");
        dataSet.setColors(ColorTemplate.COLORFUL_COLORS);
        dataSet.setValueTextColor(Color.WHITE);
        dataSet.setValueTextSize(12f);

        BarData data = new BarData(dataSet);
        data.setBarWidth(0.6f);

        productCategoriesChart.getXAxis().setValueFormatter(new IndexAxisValueFormatter(labels));
        productCategoriesChart.setData(data);
        productCategoriesChart.invalidate();
    }

    private void loadActivityStats() {
        db.collection("products").get().addOnCompleteListener(task -> {
            if (task.isSuccessful()) {
                Map<String, Integer> monthlyActivity = new TreeMap<>();
                SimpleDateFormat monthFormat = new SimpleDateFormat("MMM yyyy", Locale.getDefault());

                Calendar calendar = Calendar.getInstance();
                calendar.add(Calendar.MONTH, -5);
                for (int i = 0; i < 6; i++) {
                    monthlyActivity.put(monthFormat.format(calendar.getTime()), 0);
                    calendar.add(Calendar.MONTH, 1);
                }

                for (QueryDocumentSnapshot doc : task.getResult()) {
                    Timestamp timestamp = doc.getTimestamp("postedAt");
                    if (timestamp != null) {
                        String month = monthFormat.format(timestamp.toDate());
                        monthlyActivity.put(month, monthlyActivity.getOrDefault(month, 0) + 1);
                    }
                }
                updateActivityChart(monthlyActivity);

            } else {
                Toast.makeText(getContext(), "Failed to load activity statistics", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void updateActivityChart(Map<String, Integer> monthlyActivity) {
        ArrayList<Entry> entries = new ArrayList<>();
        ArrayList<String> labels = new ArrayList<>();

        int i = 0;
        for (Map.Entry<String, Integer> entry : monthlyActivity.entrySet()) {
            entries.add(new Entry(i, entry.getValue()));
            labels.add(entry.getKey());
            i++;
        }

        if (entries.isEmpty()) {
            entries.add(new Entry(0, 0));
            labels.add("No data");
        }

        LineDataSet dataSet = new LineDataSet(entries, "Monthly Product Listings");
        dataSet.setColor(getResources().getColor(R.color.eco_primary));
        dataSet.setValueTextColor(Color.WHITE);
        dataSet.setValueTextSize(12f);
        dataSet.setDrawFilled(true);
        dataSet.setFillColor(getResources().getColor(R.color.eco_primary));
        dataSet.setFillAlpha(100);
        dataSet.setLineWidth(2f);
        dataSet.setCircleColor(getResources().getColor(R.color.eco_accent));
        dataSet.setCircleRadius(4f);
        dataSet.setDrawValues(true);

        LineData data = new LineData(dataSet);

        activityChart.getXAxis().setValueFormatter(new IndexAxisValueFormatter(labels));
        activityChart.setData(data);
        activityChart.invalidate();
    }

    private void loadEnvironmentalStats() {
        db.collection("products").get().addOnCompleteListener(task -> {
            if (task.isSuccessful()) {
                double totalCarbonSaved = 0;
                double totalWaterSaved = 0;
                double totalEnergySaved = 0;

                Map<String, Double> categoryImpactMap = new HashMap<>();

                for (QueryDocumentSnapshot doc : task.getResult()) {
                    Double carbon = doc.getDouble("carbonSaved");
                    Double water = doc.getDouble("waterSaved");
                    Double energy = doc.getDouble("energySaved");

                    if (carbon != null) totalCarbonSaved += carbon;
                    if (water != null) totalWaterSaved += water;
                    if (energy != null) totalEnergySaved += energy;

                    String category = doc.getString("category");
                    String categoryType = doc.getString("categoryType");

                    String effectiveCategory = categoryType != null ? categoryType : category;
                    if (effectiveCategory != null && carbon != null) {
                        categoryImpactMap.put(effectiveCategory,
                                categoryImpactMap.getOrDefault(effectiveCategory, 0.0) + carbon);
                    }
                }

                carbonSavedText.setText(String.format(Locale.getDefault(), "%.1f", totalCarbonSaved));
                waterSavedText.setText(String.format(Locale.getDefault(), "%.1f", totalWaterSaved));
                energySavedText.setText(String.format(Locale.getDefault(), "%.1f", totalEnergySaved));
                updateEnvironmentalImpactChart(categoryImpactMap);

            } else {
                Toast.makeText(getContext(), "Failed to load environmental statistics", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void updateEnvironmentalImpactChart(Map<String, Double> categoryImpactMap) {
        ArrayList<BarEntry> entries = new ArrayList<>();
        ArrayList<String> labels = new ArrayList<>();

        int i = 0;
        for (Map.Entry<String, Double> entry : categoryImpactMap.entrySet()) {
            entries.add(new BarEntry(i, entry.getValue().floatValue()));
            labels.add(entry.getKey());
            i++;
        }

        if (entries.isEmpty()) {
            entries.add(new BarEntry(0, 0));
            labels.add("No data");
        }

        BarDataSet dataSet = new BarDataSet(entries, "Carbon Saved by Category (kg)");
        dataSet.setColors(ColorTemplate.VORDIPLOM_COLORS);
        dataSet.setValueTextColor(Color.WHITE);
        dataSet.setValueTextSize(12f);

        BarData data = new BarData(dataSet);
        data.setBarWidth(0.6f);

        environmentalImpactChart.getXAxis().setValueFormatter(new IndexAxisValueFormatter(labels));
        environmentalImpactChart.setData(data);
        environmentalImpactChart.invalidate();
    }

    private void setupPieChart(PieChart chart, String description) {
        chart.getDescription().setText(description);
        chart.getDescription().setTextSize(12f);
        chart.getDescription().setTextColor(Color.WHITE);
        chart.setHoleColor(getResources().getColor(R.color.eco_card));
        chart.setHoleRadius(40f);
        chart.setTransparentCircleRadius(45f);
        chart.setTransparentCircleColor(Color.DKGRAY);
        chart.setRotationAngle(0);
        chart.setRotationEnabled(true);
        chart.setUsePercentValues(true);
        chart.setEntryLabelColor(Color.WHITE);
        chart.setEntryLabelTextSize(12f);
        chart.setDrawEntryLabels(true);
        chart.getLegend().setTextColor(Color.WHITE);
        chart.setNoDataText("No data available");
        chart.setNoDataTextColor(Color.WHITE);
    }

    private void setupBarChart(BarChart chart) {
        chart.getDescription().setEnabled(false);
        chart.setDrawValueAboveBar(true);
        chart.setPinchZoom(false);
        chart.setDrawGridBackground(false);
        chart.getLegend().setTextColor(Color.WHITE);
        chart.setNoDataText("No data available");
        chart.setNoDataTextColor(Color.WHITE);

        XAxis xAxis = chart.getXAxis();
        xAxis.setGranularity(1f);
        xAxis.setCenterAxisLabels(false);
        xAxis.setPosition(XAxis.XAxisPosition.BOTTOM);
        xAxis.setDrawGridLines(false);
        xAxis.setTextColor(Color.WHITE);

        YAxis leftAxis = chart.getAxisLeft();
        leftAxis.setDrawGridLines(true);
        leftAxis.setTextColor(Color.WHITE);
        leftAxis.setSpaceTop(35f);

        YAxis rightAxis = chart.getAxisRight();
        rightAxis.setEnabled(false);
        chart.getXAxis().setLabelCount(5);
        chart.setExtraBottomOffset(10f);
    }

    private void setupLineChart(LineChart chart) {
        chart.getDescription().setEnabled(false);
        chart.setPinchZoom(true);
        chart.setDrawGridBackground(false);
        chart.getLegend().setTextColor(Color.WHITE);
        chart.setNoDataText("No data available");
        chart.setNoDataTextColor(Color.WHITE);

        XAxis xAxis = chart.getXAxis();
        xAxis.setPosition(XAxis.XAxisPosition.BOTTOM);
        xAxis.setDrawGridLines(false);
        xAxis.setTextColor(Color.WHITE);
        xAxis.setGranularity(1f);

        YAxis leftAxis = chart.getAxisLeft();
        leftAxis.setDrawGridLines(true);
        leftAxis.setTextColor(Color.WHITE);
        leftAxis.setSpaceTop(30f);

        YAxis rightAxis = chart.getAxisRight();
        rightAxis.setEnabled(false);
        chart.getXAxis().setLabelCount(6);
        chart.setExtraBottomOffset(10f);
    }

    private void setupCategoryTabs() {
        categoryTabs.addTab(categoryTabs.newTab().setText("Main Categories"));
        categoryTabs.addTab(categoryTabs.newTab().setText("Subcategories"));

        categoryTabs.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                if (tab.getPosition() == 0) {
                    mainCategoriesView.setVisibility(View.VISIBLE);
                    subcategoriesView.setVisibility(View.GONE);
                    updateMainCategoryView();
                } else {
                    mainCategoriesView.setVisibility(View.GONE);
                    subcategoriesView.setVisibility(View.VISIBLE);
                    updateSubcategoryView();
                }
            }
            @Override
            public void onTabUnselected(TabLayout.Tab tab) {
            }
            @Override
            public void onTabReselected(TabLayout.Tab tab) {
            }
        });
    }

    private void setupCategoryFilter() {
        List<String> filterOptions = new ArrayList<>(allMainCategories);
        filterOptions.add(0, "All");

        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                requireContext(),
                android.R.layout.simple_spinner_item,
                filterOptions
        );
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        categoryFilterSpinner.setAdapter(adapter);

        categoryFilterSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                currentSelectedCategory = filterOptions.get(position);
                updateDetailedCategoryAnalysis();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
    }

    private void updateDetailedCategoryAnalysis() {
        updateMainCategoryView();
        updateSubcategoryView();
        updateCategoryTable();
        updateStackedCategoryChart();
    }

    private void updateMainCategoryView() {
        ArrayList<PieEntry> entries = new ArrayList<>();

        if ("All".equals(currentSelectedCategory)) {
            for (Map.Entry<String, Integer> entry : mainCategoryCounts.entrySet()) {
                entries.add(new PieEntry(entry.getValue(), entry.getKey()));
            }
        } else {
            Integer count = mainCategoryCounts.getOrDefault(currentSelectedCategory, 0);
            entries.add(new PieEntry(count, currentSelectedCategory));
        }

        PieDataSet dataSet = new PieDataSet(entries, "Distribution by Main Category");
        dataSet.setColors(ColorTemplate.MATERIAL_COLORS);
        dataSet.setValueTextColor(Color.WHITE);
        dataSet.setValueTextSize(12f);
        dataSet.setValueFormatter(new PercentFormatter(mainCategoriesChart));

        PieData data = new PieData(dataSet);
        mainCategoriesChart.setUsePercentValues(true);
        mainCategoriesChart.setData(data);
        mainCategoriesChart.invalidate();
    }

    private void updateSubcategoryView() {
        ArrayList<BarEntry> entries = new ArrayList<>();
        ArrayList<String> labels = new ArrayList<>();

        if ("All".equals(currentSelectedCategory)) {
            Map<String, Integer> allSubcategories = new HashMap<>();

            for (Map<String, Integer> subMap : subcategoryCounts.values()) {
                for (Map.Entry<String, Integer> entry : subMap.entrySet()) {
                    allSubcategories.put(entry.getKey(),
                            allSubcategories.getOrDefault(entry.getKey(), 0) + entry.getValue());
                }
            }

            int i = 0;
            for (Map.Entry<String, Integer> entry : allSubcategories.entrySet()) {
                entries.add(new BarEntry(i, entry.getValue()));
                labels.add(entry.getKey());
                i++;
            }
        } else if (subcategoryCounts.containsKey(currentSelectedCategory)) {
            Map<String, Integer> subMap = subcategoryCounts.get(currentSelectedCategory);
            int i = 0;
            for (Map.Entry<String, Integer> entry : subMap.entrySet()) {
                entries.add(new BarEntry(i, entry.getValue()));
                labels.add(entry.getKey());
                i++;
            }
        }

        if (entries.isEmpty()) {
            entries.add(new BarEntry(0, 0));
            labels.add("No data");
        }

        BarDataSet dataSet = new BarDataSet(entries, "Products by Subcategory");
        dataSet.setColors(ColorTemplate.COLORFUL_COLORS);
        dataSet.setValueTextColor(Color.WHITE);
        dataSet.setValueTextSize(12f);

        BarData data = new BarData(dataSet);
        data.setBarWidth(0.6f);

        subcategoriesChart.getXAxis().setValueFormatter(new IndexAxisValueFormatter(labels));
        subcategoriesChart.setData(data);
        subcategoriesChart.invalidate();
    }

    private void updateCategoryTable() {
        categoryTableRows.removeAllViews();
        Map<String, Integer> dataToDisplay;
        int totalCount;

        if ("All".equals(currentSelectedCategory)) {
            dataToDisplay = mainCategoryCounts;
            totalCount = totalProducts;
        } else if (subcategoryCounts.containsKey(currentSelectedCategory)) {
            dataToDisplay = subcategoryCounts.get(currentSelectedCategory);
            totalCount = mainCategoryCounts.getOrDefault(currentSelectedCategory, 0);
        } else {
            return;
        }
        List<Map.Entry<String, Integer>> sortedEntries = new ArrayList<>(dataToDisplay.entrySet());
        sortedEntries.sort((e1, e2) -> e2.getValue().compareTo(e1.getValue()));

        int displayCount = Math.min(5, sortedEntries.size());
        for (int i = 0; i < displayCount; i++) {
            Map.Entry<String, Integer> entry = sortedEntries.get(i);

            LinearLayout row = new LinearLayout(requireContext());
            row.setLayoutParams(new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT));
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(0, 8, 0, 8);

            if (i % 2 == 0) {
                row.setBackgroundColor(getResources().getColor(R.color.eco_secondary));
            }
            TextView nameText = new TextView(requireContext());
            LinearLayout.LayoutParams nameParams = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 2);
            nameText.setLayoutParams(nameParams);
            nameText.setText(entry.getKey());
            nameText.setTextColor(Color.WHITE);
            nameText.setPadding(8, 0, 8, 0);
            row.addView(nameText);

            TextView countText = new TextView(requireContext());
            LinearLayout.LayoutParams countParams = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
            countText.setLayoutParams(countParams);
            countText.setText(String.valueOf(entry.getValue()));
            countText.setTextColor(Color.WHITE);
            countText.setGravity(android.view.Gravity.CENTER);
            countText.setPadding(8, 0, 8, 0);
            row.addView(countText);

            TextView percentText = new TextView(requireContext());
            LinearLayout.LayoutParams percentParams = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
            percentText.setLayoutParams(percentParams);
            float percentage = (totalCount > 0) ? (entry.getValue() * 100f / totalCount) : 0f;
            percentText.setText(String.format(Locale.getDefault(), "%.1f%%", percentage));
            percentText.setTextColor(Color.WHITE);
            percentText.setGravity(android.view.Gravity.CENTER);
            percentText.setPadding(8, 0, 8, 0);
            row.addView(percentText);

            categoryTableRows.addView(row);
        }
    }

    private void updateStackedCategoryChart() {
        ArrayList<String> xLabels = new ArrayList<>();
        ArrayList<IBarDataSet> dataSets = new ArrayList<>();

        if ("All".equals(currentSelectedCategory)) {
            List<Map.Entry<String, Integer>> sortedMainCategories = new ArrayList<>(mainCategoryCounts.entrySet());
            sortedMainCategories.sort((e1, e2) -> e2.getValue().compareTo(e1.getValue()));

            int displayCount = Math.min(5, sortedMainCategories.size());
            Map<String, Integer> topMainCategories = new LinkedHashMap<>();

            for (int i = 0; i < displayCount; i++) {
                Map.Entry<String, Integer> entry = sortedMainCategories.get(i);
                topMainCategories.put(entry.getKey(), entry.getValue());
                xLabels.add(entry.getKey());
            }

            int colorIndex = 0;
            int[] colors = ColorTemplate.COLORFUL_COLORS;
            Set<String> allSubcategoryNames = new HashSet<>();
            for (String mainCategory : topMainCategories.keySet()) {
                if (subcategoryCounts.containsKey(mainCategory)) {
                    allSubcategoryNames.addAll(subcategoryCounts.get(mainCategory).keySet());
                }
            }

            for (String subCategoryName : allSubcategoryNames) {
                ArrayList<BarEntry> entries = new ArrayList<>();

                for (int i = 0; i < xLabels.size(); i++) {
                    String mainCategory = xLabels.get(i);
                    int count = 0;

                    if (subcategoryCounts.containsKey(mainCategory)) {
                        Map<String, Integer> subMap = subcategoryCounts.get(mainCategory);
                        if (subMap.containsKey(subCategoryName)) {
                            count = subMap.get(subCategoryName);
                        }
                    }

                    entries.add(new BarEntry(i, count));
                }

                BarDataSet set = new BarDataSet(entries, subCategoryName);
                set.setColor(colors[colorIndex % colors.length]);
                set.setValueTextColor(Color.WHITE);
                set.setValueTextSize(10f);
                dataSets.add(set);
                colorIndex++;
            }
        } else {
            xLabels.add(currentSelectedCategory);

            if (subcategoryCounts.containsKey(currentSelectedCategory)) {
                Map<String, Integer> subMap = subcategoryCounts.get(currentSelectedCategory);
                int colorIndex = 0;
                int[] colors = ColorTemplate.COLORFUL_COLORS;

                for (Map.Entry<String, Integer> entry : subMap.entrySet()) {
                    ArrayList<BarEntry> entries = new ArrayList<>();
                    entries.add(new BarEntry(0, entry.getValue()));

                    BarDataSet set = new BarDataSet(entries, entry.getKey());
                    set.setColor(colors[colorIndex % colors.length]);
                    set.setValueTextColor(Color.WHITE);
                    set.setValueTextSize(12f);
                    dataSets.add(set);
                    colorIndex++;
                }
            }
        }

        if (dataSets.isEmpty()) {
            ArrayList<BarEntry> entries = new ArrayList<>();
            entries.add(new BarEntry(0, 0));
            BarDataSet set = new BarDataSet(entries, "No data");
            set.setColor(Color.GRAY);
            dataSets.add(set);
            xLabels.add("No data");
        }

        BarData data = new BarData(dataSets);
        data.setBarWidth(0.6f);

        stackedCategoriesChart.getXAxis().setValueFormatter(new IndexAxisValueFormatter(xLabels));
        stackedCategoriesChart.setData(data);
        stackedCategoriesChart.getData().setHighlightEnabled(false);
        stackedCategoriesChart.invalidate();
    }
}