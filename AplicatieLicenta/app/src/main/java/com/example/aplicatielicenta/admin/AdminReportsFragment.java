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
        // Required empty public constructor
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        // Inflate the layout for this fragment
        return inflater.inflate(R.layout.fragment_admin_reports, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // Inițializarea Firebase
        db = FirebaseFirestore.getInstance();

        // Inițializarea Views
        rvReports = view.findViewById(R.id.rv_reports);
        searchReports = view.findViewById(R.id.search_reports);
        tvEmptyState = view.findViewById(R.id.tv_empty_state);
        progressBar = view.findViewById(R.id.progress_bar);

        // Configurarea RecyclerView
        rvReports.setLayoutManager(new LinearLayoutManager(getContext()));

        // Inițializarea adaptorului cu lista goală
        adapter = new ReportsAdapter(getContext(), reportList, this);
        rvReports.setAdapter(adapter);

        // Încărcarea rapoartelor
        loadReports();

        // Inițializarea adaptorului după încărcarea datelor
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

                        // Extrage rapoartele și adaugă-le pe listă
                        for (DocumentSnapshot doc : task.getResult()) {
                            try {
                                Log.d(TAG, "Processing report: " + doc.getId());
                                // Mapăm manual datele pentru a evita probleme de conversie
                                Report report = new Report();
                                report.setId(doc.getId());

                                // Obține datele documentului
                                Object productId = doc.get("productId");
                                Object reason = doc.get("reason");
                                Object reportedBy = doc.get("reportedBy");
                                Object resolved = doc.get("resolved");
                                Object timestamp = doc.get("timestamp");

                                // Setează valorile, cu verificări pentru null
                                if (productId != null) report.setProductId(productId.toString());
                                if (reason != null) report.setReason(reason.toString());
                                if (reportedBy != null) report.setReportedBy(reportedBy.toString());
                                if (resolved != null) report.setResolved((Boolean) resolved);
                                if (timestamp != null) report.setTimestamp((Long) timestamp);

                                // Adaugă un titlu temporar până când detaliile sunt încărcate
                                report.setProductTitle("Loading product...");

                                reportList.add(report);
                                Log.d(TAG, "Added report: " + doc.getId() + " with productId: " +
                                        (productId != null ? productId.toString() : "null"));
                            } catch (Exception e) {
                                Log.e(TAG, "Error processing report", e);
                            }
                        }

                        // Actualizăm UI cu rapoartele fără detalii complete
                        updateUI();

                        // Încărcăm detaliile pentru fiecare produs
                        for (Report report : new ArrayList<>(reportList)) {
                            if (report.getProductId() != null && !report.getProductId().isEmpty()) {
                                loadProductDetails(report);
                            } else {
                                Log.e(TAG, "Report has null or empty productId: " + report.getId());
                            }
                        }
                    } else {
                        Log.e(TAG, "Error loading reports", task.getException());
                        showLoading(false);
                        showEmptyState("Error loading reports");
                        Toast.makeText(getContext(), "Error loading reports", Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void loadProductDetails(Report report) {
        Log.d(TAG, "Loading product details for report: " + report.getId());
        db.collection("products").document(report.getProductId())
                .get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (documentSnapshot.exists()) {
                        Log.d(TAG, "Product details loaded successfully");
                        // Completăm detaliile produsului în raport
                        String title = documentSnapshot.getString("title");
                        List<String> imageUrls = (List<String>) documentSnapshot.get("imageUrls");

                        report.setProductTitle(title != null ? title : "Untitled Product");
                        report.setProductImage(imageUrls != null && !imageUrls.isEmpty() ? imageUrls.get(0) : null);

                        // Actualizăm lista și UI-ul
                        updateReportInList(report);
                    } else {
                        Log.d(TAG, "Product not found");
                        // Produsul nu mai există, dar păstrăm raportul în listă
                        report.setProductTitle("Deleted Product");
                        updateReportInList(report);
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error loading product details", e);
                    // Adăugăm raportul chiar și fără detalii
                    report.setProductTitle("Unknown Product");
                    updateReportInList(report);
                });
    }

    private void updateReportInList(Report report) {
        // Găsim raportul în listă și îl actualizăm
        for (int i = 0; i < reportList.size(); i++) {
            if (reportList.get(i).getId().equals(report.getId())) {
                reportList.set(i, report);
                break;
            }
        }
        // Actualizăm UI-ul
        updateUI();
    }

    private void updateUI() {
        Log.d(TAG, "Updating UI started");
        if (reportList.isEmpty()) {
            Log.d(TAG, "No reports found, showing empty state");
            showEmptyState("No reports found");
        } else {
            Log.d(TAG, "Reports found, updating adapter");
            tvEmptyState.setVisibility(View.GONE);
            if (adapter != null) {
                adapter.updateList(reportList);
            }
        }
        Log.d(TAG, "Hiding loading indicator");
        showLoading(false);
        Log.d(TAG, "UI updated successfully");
    }

    private void showLoading(boolean isLoading) {
        progressBar.setVisibility(isLoading ? View.VISIBLE : View.GONE);
        rvReports.setVisibility(isLoading ? View.GONE : View.VISIBLE);
    }

    private void showEmptyState(String message) {
        tvEmptyState.setText(message);
        tvEmptyState.setVisibility(View.VISIBLE);
        rvReports.setVisibility(View.GONE);
    }

    @Override
    public void onVerificationChanged(Report report, boolean isResolved) {
        // Actualizăm starea de verificare în Firebase
        db.collection("reports").document(report.getId())
                .update("resolved", isResolved)
                .addOnSuccessListener(aVoid -> {
                    Log.d(TAG, "Report resolution updated");
                    report.setResolved(isResolved);
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error updating report resolution", e);
                    Toast.makeText(getContext(), "Error updating resolution status", Toast.LENGTH_SHORT).show();
                });
    }

    @Override
    public void onDeleteClicked(Report report) {
        // Afișăm un dialog de confirmare înainte de ștergere
        new AlertDialog.Builder(getContext())
                .setTitle("Delete Report")
                .setMessage("Are you sure you want to delete this report?")
                .setPositiveButton("Delete", (dialog, which) -> {
                    // Ștergem raportul din Firebase
                    db.collection("reports").document(report.getId())
                            .delete()
                            .addOnSuccessListener(aVoid -> {
                                Log.d(TAG, "Report successfully deleted");
                                // Eliminăm raportul din listă și actualizăm adaptorul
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