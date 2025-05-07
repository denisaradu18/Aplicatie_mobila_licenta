package com.example.aplicatielicenta.main;

import android.app.AlertDialog;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.aplicatielicenta.R;
import com.example.aplicatielicenta.adapters.TransactionsAdapter;
import com.example.aplicatielicenta.models.Product;
import com.example.aplicatielicenta.models.TransactionModel;
import com.example.aplicatielicenta.models.TransactionWithDetails;
import com.example.aplicatielicenta.transaction.TransactionUtils;
import com.facebook.shimmer.ShimmerFrameLayout;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class FragmentInbox extends Fragment {

    private static final String TAG = "FragmentInbox";
    private RecyclerView inboxRecyclerView;
    private TextView emptyInboxText;
    private TransactionsAdapter adapter;
    private List<TransactionWithDetails> transactionsList;
    private ShimmerFrameLayout shimmerLayout;

    private Map<String, Boolean> loadedTransactionIds;
    private final ExecutorService executorService = Executors.newSingleThreadExecutor(); // simplificat

    private FirebaseFirestore db;
    private FirebaseAuth auth;
    private String currentUserId;
    private boolean isLoading = false;

    public FragmentInbox() {}

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_inbox, container, false);

        inboxRecyclerView = view.findViewById(R.id.inboxRecyclerView);
        emptyInboxText = view.findViewById(R.id.emptyInboxText);
        shimmerLayout = view.findViewById(R.id.shimmerLayout);

        db = FirebaseFirestore.getInstance();
        auth = FirebaseAuth.getInstance();

        if (auth.getCurrentUser() == null) {
            emptyInboxText.setText("Trebuie să fii autentificat pentru a vedea conversațiile");
            emptyInboxText.setVisibility(View.VISIBLE);
            inboxRecyclerView.setVisibility(View.GONE);
            return view;
        }

        currentUserId = auth.getCurrentUser().getUid();
        transactionsList = new ArrayList<>();
        loadedTransactionIds = new HashMap<>();

        adapter = new TransactionsAdapter(requireContext(), transactionsList, transaction -> {
            startActivity(TransactionUtils.openChatIntent(requireContext(), transaction));
        });

        inboxRecyclerView.setLayoutManager(new LinearLayoutManager(getContext()));
        inboxRecyclerView.setAdapter(adapter);
        inboxRecyclerView.setHasFixedSize(true);
        inboxRecyclerView.setItemViewCacheSize(20);

        setupItemTouchHelper();
        executorService.execute(this::loadInbox);

        return view;
    }

    private void setupItemTouchHelper() {
        new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT) {
            @Override
            public boolean onMove(@NonNull RecyclerView recyclerView,
                                  @NonNull RecyclerView.ViewHolder viewHolder,
                                  @NonNull RecyclerView.ViewHolder target) {
                return false;
            }

            @Override
            public void onSwiped(@NonNull RecyclerView.ViewHolder viewHolder, int direction) {
                int position = viewHolder.getAdapterPosition();
                if (position == RecyclerView.NO_POSITION || position >= transactionsList.size()) {
                    adapter.notifyDataSetChanged();
                    return;
                }

                TransactionWithDetails selectedTransaction = transactionsList.get(position);
                String transactionId = selectedTransaction.getTransaction().getTransactionId();

                new AlertDialog.Builder(requireContext())
                        .setTitle("Șterge conversația?")
                        .setMessage("Ești sigur că vrei să ștergi această conversație? Mesajele nu vor mai fi vizibile.")
                        .setPositiveButton("Șterge", (dialog, which) -> {
                            db.collection("transactions").document(transactionId)
                                    .delete()
                                    .addOnSuccessListener(unused -> {
                                        transactionsList.remove(position);
                                        loadedTransactionIds.remove(transactionId);
                                        adapter.notifyItemRemoved(position);
                                        updateEmptyState();
                                    })
                                    .addOnFailureListener(e -> {
                                        adapter.notifyItemChanged(position);
                                    });
                        })
                        .setNegativeButton("Anulează", (dialog, which) -> {
                            adapter.notifyItemChanged(position);
                        })
                        .setCancelable(false)
                        .show();
            }
        }).attachToRecyclerView(inboxRecyclerView);
    }

    private void loadInbox() {
        if (isLoading) return;
        isLoading = true;

        if (getActivity() == null) {
            isLoading = false;
            return;
        }

        getActivity().runOnUiThread(() -> {
            shimmerLayout.setVisibility(View.VISIBLE);
            shimmerLayout.startShimmer();
            inboxRecyclerView.setVisibility(View.GONE);
            emptyInboxText.setVisibility(View.GONE);
        });

        db.collection("transactions")
                .whereArrayContains("participants", currentUserId)
                .orderBy("lastMessageTimestamp", Query.Direction.DESCENDING)
                .get()
                .addOnSuccessListener(querySnapshots -> {
                    transactionsList.clear();
                    loadedTransactionIds.clear();

                    for (DocumentSnapshot doc : querySnapshots.getDocuments()) {
                        TransactionModel transaction = doc.toObject(TransactionModel.class);
                        if (transaction == null) continue;

                        Product placeholderProduct = new Product();
                        placeholderProduct.setTitle(transaction.getProductTitle());
                        placeholderProduct.setImageUrl(transaction.getProductImageUrl());

                        boolean isUserBuyer = currentUserId.equals(transaction.getBuyerId());

                        TransactionWithDetails t = new TransactionWithDetails(
                                transaction,
                                placeholderProduct,
                                transaction.getOtherUsername(),
                                transaction.getLastMessage() != null ? transaction.getLastMessage() : "Conversație nouă",
                                transaction.getLastMessageTimestamp(),
                                isUserBuyer,
                                false,
                                0
                        );

                        transactionsList.add(t);
                        loadedTransactionIds.put(transaction.getTransactionId(), true);
                    }

                    if (getActivity() != null) {
                        getActivity().runOnUiThread(() -> {
                            adapter.notifyDataSetChanged();
                            updateEmptyState();
                            isLoading = false;
                        });
                    } else {
                        isLoading = false;
                    }
                })
                .addOnFailureListener(e -> {
                    updateEmptyState();
                    isLoading = false;
                });
    }

    private void updateEmptyState() {
        if (getActivity() == null) return;

        getActivity().runOnUiThread(() -> {
            shimmerLayout.stopShimmer();
            shimmerLayout.setVisibility(View.GONE);

            if (transactionsList.isEmpty()) {
                emptyInboxText.setVisibility(View.VISIBLE);
                inboxRecyclerView.setVisibility(View.GONE);
            } else {
                emptyInboxText.setVisibility(View.GONE);
                inboxRecyclerView.setVisibility(View.VISIBLE);
            }
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        executorService.execute(this::loadInbox);
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        executorService.shutdown();
    }
}
