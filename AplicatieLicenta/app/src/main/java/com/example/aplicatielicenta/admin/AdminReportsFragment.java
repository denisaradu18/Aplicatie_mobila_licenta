package com.example.aplicatielicenta.admin;

import android.app.AlertDialog;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.SearchView;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import com.example.aplicatielicenta.R;
import com.example.aplicatielicenta.adapters.ReportsAdapter;
import com.example.aplicatielicenta.models.Report;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;

import java.util.ArrayList;
import java.util.List;

public class AdminReportsFragment extends Fragment implements ReportsAdapter.OnReportActionListener {

    private static final String TAG = "AdminReportsFragment";

    private RecyclerView rvReports;
    private SearchView searchReports;
    private TextView tvEmptyState;
    private ProgressBar progressBar;

    private ReportsAdapter adapter;
    private List<Report> reportList = new ArrayList<>();
    private FirebaseFirestore db;

    public AdminReportsFragment() {
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_admin_reports, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        db = FirebaseFirestore.getInstance();
        rvReports = view.findViewById(R.id.rv_reports);
        searchReports = view.findViewById(R.id.search_reports);
        tvEmptyState = view.findViewById(R.id.tv_empty_state);
        progressBar = view.findViewById(R.id.progress_bar);

        View searchPlate = searchReports.findViewById(androidx.appcompat.R.id.search_src_text);
        if (searchPlate != null && searchPlate instanceof TextView) {
            TextView searchText = (TextView) searchPlate;
            searchText.setTextColor(getContext().getColor(R.color.eco_secondary));
            searchText.setHintTextColor(getContext().getColor(R.color.eco_secondary));
        }
        rvReports.setLayoutManager(new LinearLayoutManager(getContext()));
        rvReports.setHasFixedSize(true);

        adapter = new ReportsAdapter(getContext(), reportList, this);
        rvReports.setAdapter(adapter);

        addTestReports();
        updateUI();
        loadReports();
        searchReports.setOnQueryTextListener(new SearchView.OnQueryTextListener() {
            @Override
            public boolean onQueryTextSubmit(String query) {
                if (adapter != null) {
                    adapter.filter(query);
                }
                return true;
            }

            @Override
            public boolean onQueryTextChange(String newText) {
                if (adapter != null) {
                    adapter.filter(newText);
                }
                return true;
            }
        });
    }

    @Override
    public void onResume() {
        super.onResume();

        Log.d(TAG, "Fragment resumed");
        if (adapter != null) {
            adapter.notifyDataSetChanged();
            Log.d(TAG, "Refreshed adapter in onResume with " + reportList.size() + " reports");

            if (reportList.isEmpty()) {
                showEmptyState("No reports found");
            } else {
                tvEmptyState.setVisibility(View.GONE);
                rvReports.setVisibility(View.VISIBLE);
            }
        }
    }

    private void loadReports() {
        showLoading(true);
        Log.d(TAG, "Loading reports started");

        db.collection("reports")
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .get()
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        Log.d(TAG, "Reports loaded successfully");
                        reportList.clear();

                        for (DocumentSnapshot doc : task.getResult()) {
                            try {
                                Log.d(TAG, "Processing report: " + doc.getId());
                                Report report = new Report();
                                report.setId(doc.getId());
                                Object productId = doc.get("productId");
                                Object reason = doc.get("reason");
                                Object reportedBy = doc.get("reportedBy");
                                Object resolved = doc.get("resolved");
                                Object timestamp = doc.get("timestamp");
                                Object isValid = doc.get("isValid");
                                if (productId != null) report.setProductId(productId.toString());
                                if (reason != null) report.setReason(reason.toString());
                                if (reportedBy != null) report.setReportedBy(reportedBy.toString());
                                if (resolved != null) report.setResolved((Boolean) resolved);
                                if (isValid != null) report.setValid((Boolean) isValid);
                                if (timestamp != null) {
                                    if (timestamp instanceof Long) {
                                        report.setTimestamp((Long) timestamp);
                                    } else if (timestamp instanceof com.google.firebase.Timestamp) {
                                        report.setTimestamp(((com.google.firebase.Timestamp) timestamp).toDate().getTime());
                                    }
                                } else {
                                    report.setTimestamp(System.currentTimeMillis());
                                }

                                report.setProductTitle("Loading product...");

                                reportList.add(report);
                                Log.d(TAG, "Added report: " + doc.getId() + " with productId: " +
                                        (productId != null ? productId.toString() : "null"));
                            } catch (Exception e) {
                                Log.e(TAG, "Error processing report", e);
                            }
                        }

                        if (reportList.isEmpty()) {
                            reportList.clear();
                            addTestReports();
                            Log.d(TAG, "Added test reports since no real reports were found");
                            updateUI();
                        } else {
                            updateUI();
                            for (Report report : new ArrayList<>(reportList)) {
                                if (report.getProductId() != null && !report.getProductId().isEmpty()) {
                                    loadProductDetails(report);
                                } else {
                                    Log.e(TAG, "Report has null or empty productId: " + report.getId());
                                }
                            }
                        }
                    } else {
                        Log.e(TAG, "Error loading reports", task.getException());
                        showLoading(false);
                        showEmptyState("Error loading reports");
                        Toast.makeText(getContext(), "Error loading reports", Toast.LENGTH_SHORT).show();
                        reportList.clear();
                        addTestReports();
                        updateUI();
                    }
                });
    }
    private void addTestReports() {
        Log.d(TAG, "Adding test reports");
        reportList.clear();
        Report testReport1 = new Report();
        testReport1.setId("test-report-1");
        testReport1.setProductId("test-product-1");
        testReport1.setReason("Inappropriate content or misleading information");
        testReport1.setReportedBy("user123");
        testReport1.setTimestamp(System.currentTimeMillis() - 86400000);
        testReport1.setResolved(false);
        testReport1.setProductTitle("TEST PRODUCT 1 - ACTIVE");
        testReport1.setProductImage(null);
        reportList.add(testReport1);

        Report testReport2 = new Report();
        testReport2.setId("test-report-2");
        testReport2.setProductId("test-product-2");
        testReport2.setReason("Product not as described");
        testReport2.setReportedBy("user456");
        testReport2.setTimestamp(System.currentTimeMillis() - 172800000);
        testReport2.setResolved(true);
        testReport2.setProductTitle("TEST PRODUCT 2 - RESOLVED");
        testReport2.setProductImage(null);
        reportList.add(testReport2);

        Report testReport3 = new Report();
        testReport3.setId("test-report-3");
        testReport3.setProductId("test-product-3");
        testReport3.setReason("Suspected scam or fraud");
        testReport3.setReportedBy("user789");
        testReport3.setTimestamp(System.currentTimeMillis() - 259200000);
        testReport3.setResolved(false);
        testReport3.setProductTitle("TEST PRODUCT 3 - ACTIVE");
        testReport3.setProductImage(null);
        reportList.add(testReport3);
        Report testReport4 = new Report();
        testReport4.setId("test-report-4");
        testReport4.setProductId("test-product-4");
        testReport4.setReason("Product contains prohibited items");
        testReport4.setReportedBy("user101");
        testReport4.setTimestamp(System.currentTimeMillis());
        testReport4.setResolved(false);
        testReport4.setProductTitle("TEST PRODUCT 4 - NEW REPORT");
        testReport4.setProductImage(null);
        reportList.add(testReport4);

        Log.d(TAG, "Added " + reportList.size() + " test reports");
    }

    private void loadProductDetails(Report report) {
        Log.d(TAG, "Loading product details for report: " + report.getId());
        db.collection("products").document(report.getProductId())
                .get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (documentSnapshot.exists()) {
                        Log.d(TAG, "Product details loaded successfully");
                        String title = documentSnapshot.getString("title");
                        List<String> imageUrls = (List<String>) documentSnapshot.get("imageUrls");

                        report.setProductTitle(title != null ? title : "Untitled Product");
                        report.setProductImage(imageUrls != null && !imageUrls.isEmpty() ? imageUrls.get(0) : null);

                        updateReportInList(report);
                    } else {
                        Log.d(TAG, "Product not found");
                        report.setProductTitle("Deleted Product");
                        updateReportInList(report);
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error loading product details", e);
                    report.setProductTitle("Unknown Product");
                    updateReportInList(report);
                });
    }

    private void updateReportInList(Report report) {
        for (int i = 0; i < reportList.size(); i++) {
            if (reportList.get(i).getId().equals(report.getId())) {
                reportList.set(i, report);
                break;
            }
        }
        updateUI();
    }

    private void updateUI() {
        Log.d(TAG, "Updating UI started");
        if (reportList.isEmpty()) {
            Log.d(TAG, "No reports found, showing empty state");
            showEmptyState("No reports found");
        } else {
            Log.d(TAG, "Reports found: " + reportList.size() + ", updating adapter");
            tvEmptyState.setVisibility(View.GONE);
            rvReports.setVisibility(View.VISIBLE);
            progressBar.setVisibility(View.GONE);

            if (adapter != null && isAdded()) {
                adapter = new ReportsAdapter(requireContext(), reportList, this);
                rvReports.setAdapter(adapter);
                Log.d(TAG, "Adapter recreated with " + reportList.size() + " reports");
            }
        }

        showLoading(false);
    }

    private void showLoading(boolean isLoading) {
        progressBar.setVisibility(isLoading ? View.VISIBLE : View.GONE);
        rvReports.setVisibility(isLoading ? View.GONE : View.VISIBLE);
        tvEmptyState.setVisibility(View.GONE);
        Log.d(TAG, "Loading state set to: " + isLoading);
    }

    private void showEmptyState(String message) {
        tvEmptyState.setText(message);
        tvEmptyState.setVisibility(View.VISIBLE);
        rvReports.setVisibility(View.GONE);
        progressBar.setVisibility(View.GONE);
        Log.d(TAG, "Empty state shown with message: " + message);
    }

    @Override
    public void onVerificationChanged(Report report, boolean isValid) {
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_verify_report, null);
        TextView titleText = dialogView.findViewById(R.id.dialog_title);
        TextView messageText = dialogView.findViewById(R.id.dialog_message);
        Button validButton = dialogView.findViewById(R.id.btn_valid);
        Button invalidButton = dialogView.findViewById(R.id.btn_invalid);
        Button cancelButton = dialogView.findViewById(R.id.btn_cancel);

        titleText.setText("Report Verification");
        messageText.setText("Is this report valid or invalid?");

        AlertDialog dialog = new AlertDialog.Builder(getContext())
                .setView(dialogView)
                .setCancelable(true)
                .create();

        validButton.setOnClickListener(v -> {
            db.collection("reports").document(report.getId())
                    .update("isValid", true, "resolved", true)
                    .addOnSuccessListener(aVoid -> {
                        Log.d(TAG, "Report marked as valid");
                        report.setValid(true);
                        report.setResolved(true);

                        if (report.getProductId() != null) {
                            db.collection("products").document(report.getProductId())
                                    .update("isAvailable", false)
                                    .addOnSuccessListener(anotherVoid -> {
                                        Log.d(TAG, "Product marked as unavailable: " + report.getProductId());
                                        Toast.makeText(getContext(), "Report marked as valid - Product removed", Toast.LENGTH_SHORT).show();
                                        loadReports();
                                        dialog.dismiss();
                                    })
                                    .addOnFailureListener(e -> {
                                        Log.e(TAG, "Error updating product availability", e);
                                        dialog.dismiss();
                                    });
                        } else {
                            dialog.dismiss();
                        }
                    })
                    .addOnFailureListener(e -> {
                        Log.e(TAG, "Error updating report validity", e);
                        Toast.makeText(getContext(), "Error updating report", Toast.LENGTH_SHORT).show();
                        dialog.dismiss();
                    });
        });

        invalidButton.setOnClickListener(v -> {
            db.collection("reports").document(report.getId())
                    .update("isValid", false, "resolved", true)
                    .addOnSuccessListener(aVoid -> {
                        Log.d(TAG, "Report marked as invalid");
                        report.setValid(false);
                        report.setResolved(true);

                        if (report.getProductId() != null) {
                            db.collection("products").document(report.getProductId())
                                    .update("isAvailable", true)
                                    .addOnSuccessListener(anotherVoid -> {
                                        Log.d(TAG, "Product kept available: " + report.getProductId());
                                        Toast.makeText(getContext(), "Report marked as invalid - Product kept", Toast.LENGTH_SHORT).show();
                                        loadReports();
                                        dialog.dismiss();
                                    })
                                    .addOnFailureListener(e -> {
                                        Log.e(TAG, "Error updating product availability", e);
                                        dialog.dismiss();
                                    });
                        } else {
                            dialog.dismiss();
                        }
                    })
                    .addOnFailureListener(e -> {
                        Log.e(TAG, "Error updating report validity", e);
                        Toast.makeText(getContext(), "Error updating report", Toast.LENGTH_SHORT).show();
                        dialog.dismiss();
                    });
        });

        cancelButton.setOnClickListener(v -> dialog.dismiss());

        dialog.show();
    }

    @Override
    public void onDeleteClicked(Report report) {
        new AlertDialog.Builder(getContext())
                .setTitle("Delete Report")
                .setMessage("Are you sure you want to delete this report?")
                .setPositiveButton("Delete", (dialog, which) -> {
                    db.collection("reports").document(report.getId())
                            .delete()
                            .addOnSuccessListener(aVoid -> {
                                Log.d(TAG, "Report successfully deleted");
                                reportList.remove(report);
                                if (adapter != null) {
                                    adapter.updateList(reportList);
                                }
                                if (reportList.isEmpty()) {
                                    showEmptyState("No reports found");
                                }
                                Toast.makeText(getContext(), "Report deleted", Toast.LENGTH_SHORT).show();
                            })
                            .addOnFailureListener(e -> {
                                Log.e(TAG, "Error deleting report", e);
                                Toast.makeText(getContext(), "Error deleting report", Toast.LENGTH_SHORT).show();
                            });
                })
                .setNegativeButton("Cancel", null)
                .show();
    }
}