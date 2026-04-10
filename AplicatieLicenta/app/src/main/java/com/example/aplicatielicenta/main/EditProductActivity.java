package com.example.aplicatielicenta.main;

import android.app.ProgressDialog;
import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.aplicatielicenta.R;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;

public class EditProductActivity extends AppCompatActivity {

    private static final String TAG = "EditProductActivity";

    private EditText etTitle;
    private EditText etDescription;
    private EditText etPickupTimes;
    private EditText etPickupInstructions;
    private Button btnSave;
    private ImageButton btnBack;
    private ImageButton btnMore;
    private TextView tvLocation;

    private String productId;
    private String productCategory;
    private ProgressDialog progressDialog;

    // Avoid complex UI features for now
    private double latitude;
    private double longitude;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        try {
            setContentView(R.layout.activity_edit_product);

            initializeBasicUI();
            progressDialog = new ProgressDialog(this);
            progressDialog.setMessage("Loading product...");
            progressDialog.setCancelable(true);
            progressDialog.show();

            btnBack.setOnClickListener(v -> {
                finish();
            });

            btnMore.setOnClickListener(v -> {
                markProductAsInactive();
            });

            Intent intent = getIntent();
            if (intent != null) {
                productId = intent.getStringExtra("PRODUCT_ID");
                if (productId == null || productId.isEmpty()) {
                    showError("No product ID provided");
                    return;
                }

                loadBasicData(intent);
            } else {
                showError("No product data received");
                return;
            }
            btnSave.setOnClickListener(v -> saveBasicData());

        } catch (Exception e) {
            Log.e(TAG, "Error in onCreate: " + e.getMessage(), e);
            showError("Error initializing: " + e.getMessage());
        }
    }

    private void initializeBasicUI() {
        etTitle = findViewById(R.id.et_title);
        etDescription = findViewById(R.id.et_description);
        etPickupTimes = findViewById(R.id.et_pickup_times);
        etPickupInstructions = findViewById(R.id.et_pickup_instructions);
        btnSave = findViewById(R.id.btn_post);
        btnBack = findViewById(R.id.btn_back);
        btnMore = findViewById(R.id.btn_more);
        tvLocation = findViewById(R.id.tv_location_info);
    }

    private void loadBasicData(Intent intent) {
        try {
            etTitle.setText(intent.getStringExtra("title") != null ? intent.getStringExtra("title") : "");
            etDescription.setText(intent.getStringExtra("description") != null ? intent.getStringExtra("description") : "");
            etPickupTimes.setText(intent.getStringExtra("pickupTimes") != null ? intent.getStringExtra("pickupTimes") : "");
            etPickupInstructions.setText(intent.getStringExtra("pickupInstructions") != null ? intent.getStringExtra("pickupInstructions") : "");

            productCategory = intent.getStringExtra("category");
            latitude = intent.getDoubleExtra("latitude", 0.0);
            longitude = intent.getDoubleExtra("longitude", 0.0);
            tvLocation.setText("Location information preserved");

            if (progressDialog != null && progressDialog.isShowing()) {
                progressDialog.dismiss();
            }
        } catch (Exception e) {
            Log.e(TAG, "Error loading data: " + e.getMessage(), e);
            showError("Error loading data: " + e.getMessage());
        }
    }

    private void saveBasicData() {
        if (etTitle.getText().toString().trim().isEmpty()) {
            Toast.makeText(this, "Please enter a title", Toast.LENGTH_SHORT).show();
            return;
        }

        try {
            btnSave.setEnabled(false);
            btnSave.setText("Saving...");

            Map<String, Object> updates = new HashMap<>();
            updates.put("title", etTitle.getText().toString().trim());
            updates.put("description", etDescription.getText().toString().trim());
            updates.put("pickupTimes", etPickupTimes.getText().toString().trim());
            updates.put("pickupInstructions", etPickupInstructions.getText().toString().trim());

            updates.put("latitude", latitude);
            updates.put("longitude", longitude);

            FirebaseFirestore.getInstance().collection("products")
                    .document(productId)
                    .update(updates)
                    .addOnSuccessListener(aVoid -> {
                        Toast.makeText(this, "Product updated successfully", Toast.LENGTH_SHORT).show();
                        finish();
                    })
                    .addOnFailureListener(e -> {
                        String errorMessage = "Failed to update: " + e.getMessage();
                        Log.e(TAG, errorMessage);
                        Toast.makeText(this, errorMessage, Toast.LENGTH_SHORT).show();
                        btnSave.setEnabled(true);
                        btnSave.setText("Save Changes");
                    });
        } catch (Exception e) {
            Log.e(TAG, "Error saving product: " + e.getMessage());
            Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            btnSave.setEnabled(true);
            btnSave.setText("Save Changes");
        }
    }

    private void markProductAsInactive() {
        FirebaseFirestore.getInstance().collection("products")
                .document(productId)
                .update("isAvailable", false)
                .addOnSuccessListener(aVoid -> {
                    Toast.makeText(this, "Product marked as inactive", Toast.LENGTH_SHORT).show();
                    finish();
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    Log.e(TAG, "Error marking product as inactive", e);
                });
    }

    private void showError(String message) {
        if (progressDialog != null && progressDialog.isShowing()) {
            progressDialog.dismiss();
        }
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
        Log.e(TAG, message);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (progressDialog != null && progressDialog.isShowing()) {
            progressDialog.dismiss();
        }
    }
}