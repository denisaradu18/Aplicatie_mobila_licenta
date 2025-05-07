package com.example.aplicatielicenta.main;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;

import com.example.aplicatielicenta.R;
import com.github.mikephil.charting.charts.BarChart;
import com.github.mikephil.charting.components.XAxis;
import com.github.mikephil.charting.components.YAxis;
import com.github.mikephil.charting.data.BarData;
import com.github.mikephil.charting.data.BarDataSet;
import com.github.mikephil.charting.data.BarEntry;
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.List;

public class ImpactActivity extends AppCompatActivity {

    private TextView textCO2Saved, textFlights, textDevices, textStats;
    private BarChart impactBarChart;
    private Button btnShareImpact;

    private final double CO2_PER_ITEM_KG = 1.25; // Ex. 1.25kg CO2 per item
    private final double FLIGHTS_PER_KG = 0.08;  // Ex. 0.08 flight equivalent per kg
    private final double SMARTPHONES_PER_KG = 65.0; // Approx. 1kg = 65 phones charged

    private int itemsOffered = 0;
    private int itemsReceived = 0;
    private long daysActive = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_impact);

        textCO2Saved = findViewById(R.id.textCO2Saved);
        textFlights = findViewById(R.id.textFlights);
        textDevices = findViewById(R.id.textDevices);
        textStats = findViewById(R.id.textStats);
        impactBarChart = findViewById(R.id.impactBarChart);
        btnShareImpact = findViewById(R.id.btn_share_impact);

        fetchUserImpactData();

        btnShareImpact.setOnClickListener(v -> {
            String shareText = "I saved " + textCO2Saved.getText().toString() +
                    " of CO₂ and helped the planet 🌍. Join me in reducing waste!";
            Intent intent = new Intent(Intent.ACTION_SEND);
            intent.setType("text/plain");
            intent.putExtra(Intent.EXTRA_TEXT, shareText);
            startActivity(Intent.createChooser(intent, "Share your impact"));
        });
    }

    private void fetchUserImpactData() {
        String userId = FirebaseAuth.getInstance().getCurrentUser().getUid();
        FirebaseFirestore db = FirebaseFirestore.getInstance();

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
                    }

                    long now = System.currentTimeMillis();
                    long diffDays = (now - earliest) / (1000 * 60 * 60 * 24);
                    daysActive = Math.max(1, diffDays);

                    db.collection("transactions")
                            .whereEqualTo("buyerId", userId)
                            .get()
                            .addOnSuccessListener(transactions -> {
                                itemsReceived = transactions.size();
                                updateUI();
                            });
                });
    }

    private void updateUI() {
        int totalItems = itemsOffered + itemsReceived;
        double totalCO2 = totalItems * CO2_PER_ITEM_KG;
        double flightsAvoided = totalCO2 * FLIGHTS_PER_KG;
        double phonesCharged = totalCO2 * SMARTPHONES_PER_KG;

        textCO2Saved.setText(String.format("%.1f kg CO₂e", totalCO2));
        textFlights.setText(String.format("Equivalent to %.0f flights avoided", flightsAvoided));
        textDevices.setText(String.format("%.0f smartphones charged", phonesCharged));
        textStats.setText(String.format("• %d items offered\n• %d items received\n• %d days active",
                itemsOffered, itemsReceived, daysActive));

        showBarChart(itemsOffered, itemsReceived);
    }

    private void showBarChart(int offered, int received) {
        List<BarEntry> entries = new ArrayList<>();
        entries.add(new BarEntry(0, offered));
        entries.add(new BarEntry(1, received));

        BarDataSet dataSet = new BarDataSet(entries, "User Activity");
        dataSet.setColors(getResources().getColor(R.color.green), getResources().getColor(R.color.green));
        dataSet.setValueTextSize(12f);

        BarData data = new BarData(dataSet);
        impactBarChart.setData(data);

        XAxis xAxis = impactBarChart.getXAxis();
        xAxis.setValueFormatter(new IndexAxisValueFormatter(new String[]{"Offered", "Received"}));
        xAxis.setPosition(XAxis.XAxisPosition.BOTTOM);
        xAxis.setGranularity(1f);
        xAxis.setTextSize(12f);
        xAxis.setDrawGridLines(false);

        YAxis leftAxis = impactBarChart.getAxisLeft();
        leftAxis.setTextSize(12f);
        impactBarChart.getAxisRight().setEnabled(false);

        impactBarChart.getDescription().setEnabled(false);
        impactBarChart.invalidate();
    }
}
