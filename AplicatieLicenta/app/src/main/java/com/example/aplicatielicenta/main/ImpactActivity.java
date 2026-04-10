package com.example.aplicatielicenta.main;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;

import com.example.aplicatielicenta.R;
import com.example.aplicatielicenta.models.EnvironmentalImpact;
import com.github.mikephil.charting.charts.BarChart;
import com.github.mikephil.charting.charts.PieChart;
import com.github.mikephil.charting.components.Legend;
import com.github.mikephil.charting.components.XAxis;
import com.github.mikephil.charting.components.YAxis;
import com.github.mikephil.charting.data.BarData;
import com.github.mikephil.charting.data.BarDataSet;
import com.github.mikephil.charting.data.BarEntry;
import com.github.mikephil.charting.data.PieData;
import com.github.mikephil.charting.data.PieDataSet;
import com.github.mikephil.charting.data.PieEntry;
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter;
import com.github.mikephil.charting.formatter.ValueFormatter;
import com.github.mikephil.charting.utils.ColorTemplate;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ImpactActivity extends AppCompatActivity {

    private TextView textCO2Saved, textFlights, textDevices, textStats;
    private TextView textWaterSaved, textEnergySaved, textTreesPlanted;
    private BarChart impactBarChart;
    private PieChart categoryImpactChart;
    private Button btnShareImpact;

    private double totalCO2Saved = 0;
    private double totalWaterSaved = 0;
    private double totalEnergySaved = 0;
    private double totalWasteReduction = 0;

    private Map<String, Double> categoryCO2Impact = new HashMap<>();

    private int itemsOffered = 0;
    private int itemsReceived = 0;
    private long daysActive = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_impact);

        initializeViews();
        fetchUserImpactData();

        btnShareImpact.setOnClickListener(v -> shareImpact());
    }

    private void initializeViews() {
        textCO2Saved = findViewById(R.id.textCO2Saved);
        textFlights = findViewById(R.id.textFlights);
        textDevices = findViewById(R.id.textDevices);
        textStats = findViewById(R.id.textStats);

        textWaterSaved = findViewById(R.id.water_saved_label);
        textEnergySaved = findViewById(R.id.energy_saved_label);
        textTreesPlanted = findViewById(R.id.trees_planted_label);

        impactBarChart = findViewById(R.id.impactBarChart);
        categoryImpactChart = findViewById(R.id.categoryImpactChart);
        btnShareImpact = findViewById(R.id.refresh_impact_button);

        setupBarChart();
        setupPieChart();
    }

    private void setupBarChart() {
        impactBarChart.getDescription().setEnabled(false);
        impactBarChart.setDrawGridBackground(false);
        impactBarChart.setDrawBarShadow(false);
        impactBarChart.setHighlightFullBarEnabled(false);

        impactBarChart.setDrawValueAboveBar(true);
        impactBarChart.setPinchZoom(false);
        impactBarChart.setDrawGridBackground(false);

        XAxis xAxis = impactBarChart.getXAxis();
        xAxis.setPosition(XAxis.XAxisPosition.BOTTOM);
        xAxis.setDrawGridLines(false);
        xAxis.setGranularity(1f);
        xAxis.setTextColor(Color.WHITE);

        YAxis leftAxis = impactBarChart.getAxisLeft();
        leftAxis.setDrawGridLines(true);
        leftAxis.setSpaceTop(35f);
        leftAxis.setAxisMinimum(0f);
        leftAxis.setTextColor(Color.WHITE);

        impactBarChart.getAxisRight().setEnabled(false);
        impactBarChart.getLegend().setEnabled(true);
        impactBarChart.getLegend().setTextColor(Color.WHITE);
    }

    private void setupPieChart() {
        try {
            categoryImpactChart.setUsePercentValues(true);
            categoryImpactChart.getDescription().setEnabled(false);

            categoryImpactChart.setExtraOffsets(5, 10, 5, 5);

            categoryImpactChart.setDrawHoleEnabled(true);
            categoryImpactChart.setHoleColor(getResources().getColor(R.color.eco_card));
            categoryImpactChart.setTransparentCircleRadius(61f);
            categoryImpactChart.setHoleRadius(58f);
            categoryImpactChart.setCenterText("Impact by\nCategory");
            categoryImpactChart.setCenterTextSize(14f);
            categoryImpactChart.setCenterTextColor(Color.WHITE);

            Legend legend = categoryImpactChart.getLegend();
            legend.setVerticalAlignment(Legend.LegendVerticalAlignment.TOP);
            legend.setHorizontalAlignment(Legend.LegendHorizontalAlignment.RIGHT);
            legend.setOrientation(Legend.LegendOrientation.VERTICAL);
            legend.setDrawInside(false);
            legend.setTextColor(Color.WHITE);
        } catch (Exception e) {
            Log.e("ImpactActivity", "Error setting up pie chart", e);
        }
    }

    private void fetchUserImpactData() {
        String userId = FirebaseAuth.getInstance().getCurrentUser().getUid();
        FirebaseFirestore db = FirebaseFirestore.getInstance();

        showLoading(true);

        totalCO2Saved = 0;
        totalWaterSaved = 0;
        totalEnergySaved = 0;
        totalWasteReduction = 0;
        categoryCO2Impact.clear();

        db.collection("products")
                .whereEqualTo("userId", userId)
                .get()
                .addOnSuccessListener(query -> {
                    itemsOffered = query.size();
                    long earliest = System.currentTimeMillis();

                    for (QueryDocumentSnapshot doc : query) {
                        Long postedMillis = doc.getTimestamp("postedAt") != null ?
                                doc.getTimestamp("postedAt").toDate().getTime() : System.currentTimeMillis();
                        earliest = Math.min(earliest, postedMillis);

                        calculateProductImpact(doc);
                    }

                    long now = System.currentTimeMillis();
                    long diffDays = (now - earliest) / (1000 * 60 * 60 * 24);
                    daysActive = Math.max(1, diffDays);

                    db.collection("transactions")
                            .whereEqualTo("buyerId", userId)
                            .get()
                            .addOnSuccessListener(transactions -> {
                                itemsReceived = transactions.size();
                                updateUIWithImpact();
                                showLoading(false);
                            })
                            .addOnFailureListener(e -> {
                                showLoading(false);
                                Log.e("ImpactActivity", "Error fetching transactions: ", e);
                            });
                })
                .addOnFailureListener(e -> {
                    showLoading(false);
                    Log.e("ImpactActivity", "Error fetching products: ", e);
                });
    }

    private void calculateProductImpact(QueryDocumentSnapshot doc) {
        String mainCategory = doc.getString("mainCategory");
        String quantity = doc.getString("quantity");

        double quantityValue = 1.0;
        if (quantity != null && !quantity.isEmpty()) {
            try {
                quantityValue = parseQuantityString(quantity);
            } catch (NumberFormatException e) {
                Log.e("ImpactActivity", "Error parsing quantity: " + quantity, e);
                quantityValue = 1.0; // Default value
            }
        }

        if (mainCategory == null || mainCategory.isEmpty()) {
            mainCategory = doc.getString("categoryType");
        }

        if (mainCategory == null || mainCategory.isEmpty()) {
            mainCategory = "Miscellaneous";
        }

        double co2Saved = EnvironmentalImpact.calculateCarbonSaved(mainCategory, quantityValue);
        double waterSaved = EnvironmentalImpact.calculateWaterSaved(mainCategory, quantityValue);
        double energySaved = EnvironmentalImpact.calculateEnergySaved(mainCategory, quantityValue);
        double wasteReduction = EnvironmentalImpact.calculateWasteReduction(mainCategory, quantityValue);

        totalCO2Saved += co2Saved;
        totalWaterSaved += waterSaved;
        totalEnergySaved += energySaved;
        totalWasteReduction += wasteReduction;

        Double categoryTotal = categoryCO2Impact.getOrDefault(mainCategory, 0.0);
        categoryCO2Impact.put(mainCategory, categoryTotal + co2Saved);
    }

    private double parseQuantityString(String quantity) {
        if (quantity == null || quantity.isEmpty()) {
            return 1.0;
        }

        String trimmed = quantity.trim().toLowerCase();

        if (trimmed.equals("select quantity") || trimmed.equals("select")) {
            return 1.0;
        }

        if (trimmed.contains("+")) {
            String[] parts = trimmed.split("\\+");
            if (parts.length > 0) {
                try {
                    return Double.parseDouble(parts[0].trim());
                } catch (NumberFormatException e) {
                    return 1.0;
                }
            }
        }

        if (trimmed.contains(" ")) {
            String[] parts = trimmed.split("\\s+");
            if (parts.length > 0) {
                try {
                    return Double.parseDouble(parts[0]);
                } catch (NumberFormatException e) {
                    for (String part : parts) {
                        try {
                            return Double.parseDouble(part);
                        } catch (NumberFormatException ignored) {
                        }
                    }
                    return 1.0;
                }
            }
        }

        try {
            return Double.parseDouble(trimmed);
        } catch (NumberFormatException e) {
            return 1.0;
        }
    }

    private void updateUIWithImpact() {
        Map<String, Double> equivalents = EnvironmentalImpact.calculateEquivalents(totalCO2Saved);

        DecimalFormat df = new DecimalFormat("###,###.#");
        textCO2Saved.setText(df.format(totalCO2Saved) + " kg CO₂e");

        double flightsAvoided = equivalents.get("flights_km") / 1000;
        double phonesCharged = equivalents.get("phone_charges");

        textFlights.setText(String.format("Equivalent to %.1f km air travel avoided", flightsAvoided));
        textDevices.setText(String.format("%.0f smartphone charges saved", phonesCharged));

        textStats.setText(String.format("• %d items offered\n• %d items received\n• %d days active",
                itemsOffered, itemsReceived, daysActive));

        textWaterSaved.setText(String.format("Water Saved: %s liters", df.format(totalWaterSaved)));
        textEnergySaved.setText(String.format("Energy Saved: %s kWh", df.format(totalEnergySaved)));
        textTreesPlanted.setText(String.format("Equivalent to %.1f tree months",
                equivalents.get("trees_month")));

        updateActivityChart();
        updateCategoryImpactChart();
    }

    private void updateActivityChart() {
        try {
            List<BarEntry> entries = new ArrayList<>();
            entries.add(new BarEntry(0, (float) totalCO2Saved));
            entries.add(new BarEntry(1, (float) totalWaterSaved / 100));
            entries.add(new BarEntry(2, (float) totalEnergySaved));
            entries.add(new BarEntry(3, (float) totalWasteReduction));

            BarDataSet dataSet = new BarDataSet(entries, "Environmental Impact");
            dataSet.setColors(
                    getResources().getColor(R.color.eco_primary),
                    getResources().getColor(R.color.eco_green_light),
                    getResources().getColor(R.color.eco_accent),
                    getResources().getColor(R.color.eco_primary_dark)
            );
            dataSet.setValueTextSize(12f);
            dataSet.setValueTextColor(Color.WHITE);

            dataSet.setValueFormatter(new ValueFormatter() {
                @Override
                public String getFormattedValue(float value) {
                    DecimalFormat df = new DecimalFormat("###,###.#");
                    return df.format(value);
                }
            });

            BarData data = new BarData(dataSet);
            impactBarChart.setData(data);

            final String[] labels = new String[]{"CO₂ (kg)", "Water (×100L)", "Energy (kWh)", "Waste (kg)"};
            impactBarChart.getXAxis().setValueFormatter(new IndexAxisValueFormatter(labels));

            impactBarChart.animateY(800);
            impactBarChart.invalidate();
        } catch (Exception e) {
            Log.e("ImpactActivity", "Error updating activity chart", e);
        }
    }

    private void updateCategoryImpactChart() {
        try {
            List<PieEntry> entries = new ArrayList<>();

            for (Map.Entry<String, Double> entry : categoryCO2Impact.entrySet()) {
                if (entry.getValue() > 0) {
                    entries.add(new PieEntry(entry.getValue().floatValue(), entry.getKey()));
                }
            }

            if (entries.isEmpty()) {
                entries.add(new PieEntry(1f, "No Impact Data"));
            }

            PieDataSet dataSet = new PieDataSet(entries, "Impact by Category");
            dataSet.setColors(ColorTemplate.MATERIAL_COLORS);
            dataSet.setValueTextColor(Color.WHITE);
            dataSet.setValueTextSize(12f);
            dataSet.setSliceSpace(3f);
            dataSet.setSelectionShift(5f);

            PieData data = new PieData(dataSet);
            data.setValueFormatter(new ValueFormatter() {
                @Override
                public String getFormattedValue(float value) {
                    return String.format("%.1f%%", value);
                }
            });

            categoryImpactChart.setData(data);
            categoryImpactChart.animateY(1000);
            categoryImpactChart.invalidate();
        } catch (Exception e) {
            Log.e("ImpactActivity", "Error updating category chart", e);
        }
    }

    private void showLoading(boolean isLoading) {
        View progressBar = findViewById(R.id.progressBar);
        if (progressBar != null) {
            progressBar.setVisibility(isLoading ? View.VISIBLE : View.GONE);
        }
    }

    private void shareImpact() {
        DecimalFormat df = new DecimalFormat("###,###.#");

        String shareText = "My Environmental Impact \n\n" +
                "🌍 " + df.format(totalCO2Saved) + " kg CO₂e saved\n" +
                "💧 " + df.format(totalWaterSaved) + " liters of water saved\n" +
                "⚡ " + df.format(totalEnergySaved) + " kWh of energy saved\n\n" +
                "That's equivalent to:\n" +
                "✈️ " + df.format(EnvironmentalImpact.calculateEquivalents(totalCO2Saved).get("flights_km")) + " km of air travel avoided\n" +
                "🌳 " + df.format(EnvironmentalImpact.calculateEquivalents(totalCO2Saved).get("trees_month")) + " months of tree growth\n\n" +
                "Join me in making a difference! 🌿";

        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType("text/plain");
        intent.putExtra(Intent.EXTRA_TEXT, shareText);
        startActivity(Intent.createChooser(intent, "Share your impact"));
    }
}