package com.example.aplicatielicenta.main;

import android.app.AlertDialog;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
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
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

public class FragmentInbox extends Fragment {

    private static final String TAG = "FragmentInbox";
    private RecyclerView inboxRecyclerView;
    private TextView emptyInboxText;
    private TransactionsAdapter adapter;
    private List<TransactionWithDetails> transactionsList;
    private ProgressBar progressBar;

    private Map<String, Boolean> loadedTransactionIds;
    private final ExecutorService executorService = Executors.newSingleThreadExecutor();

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
        progressBar = view.findViewById(R.id.shimmerLayout);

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

                AlertDialog dialog = new AlertDialog.Builder(requireContext())
                        .setTitle("Șterge conversația?")
                        .setMessage("Ești sigur că vrei să ștergi această conversație? Mesajele nu vor mai fi vizibile.")
                        .setPositiveButton("Șterge", (dialogInt, which) -> {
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
                        .setNegativeButton("Anulează", (dialogInt, which) -> {
                            adapter.notifyItemChanged(position);
                        })
                        .setCancelable(false)
                        .create();

                dialog.setOnShowListener(di -> {
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(getResources().getColor(R.color.black));
                    dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setTextColor(getResources().getColor(R.color.black));
                });
                dialog.show();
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
            progressBar.setVisibility(View.VISIBLE);
            inboxRecyclerView.setVisibility(View.GONE);
            emptyInboxText.setVisibility(View.GONE);
        });

        db.collection("transactions")
                .whereArrayContains("participants", currentUserId)
                .orderBy("lastMessageTimestamp", Query.Direction.DESCENDING)
                .limit(15)
                .get()
                .addOnSuccessListener(querySnapshots -> {
                    transactionsList.clear();
                    loadedTransactionIds.clear();

                    Map<String, TransactionWithDetails> transactionsByProduct = new HashMap<>();
                    AtomicInteger processedCount = new AtomicInteger(0);
                    int totalTransactions = querySnapshots.size();

                    if (totalTransactions == 0) {
                        postProcessInbox(transactionsByProduct);
                        return;
                    }

                    for (DocumentSnapshot doc : querySnapshots.getDocuments()) {
                        TransactionModel transaction = doc.toObject(TransactionModel.class);
                        if (transaction == null) {
                            if (processedCount.incrementAndGet() == totalTransactions) {
                                postProcessInbox(transactionsByProduct);
                            }
                            continue;
                        }

                        String status = transaction.getStatus();
                        if (!isAcceptedOrCompleted(status)) {
                            if (processedCount.incrementAndGet() == totalTransactions) {
                                postProcessInbox(transactionsByProduct);
                            }
                            continue;
                        }

                        String productId = transaction.getProductId();

                        boolean shouldReplace = false;
                        if (transactionsByProduct.containsKey(productId)) {
                            String existingStatus = transactionsByProduct.get(productId).getTransaction().getStatus();
                            if ("completed".equals(status) && "accepted".equals(existingStatus)) {
                                shouldReplace = true;
                            }
                        } else {
                            shouldReplace = true;
                        }

                        if (!shouldReplace) {
                            if (processedCount.incrementAndGet() == totalTransactions) {
                                postProcessInbox(transactionsByProduct);
                            }
                            continue;
                        }

                        processTransaction(transaction, transactionsByProduct, () -> {
                            if (processedCount.incrementAndGet() == totalTransactions) {
                                postProcessInbox(transactionsByProduct);
                            }
                        });
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error loading inbox", e);
                    updateEmptyState();
                    isLoading = false;
                });
    }

    private void processTransaction(TransactionModel transaction,
                                    Map<String, TransactionWithDetails> transactionsByProduct,
                                    Runnable onComplete) {
        String productId = transaction.getProductId();
        Product product = new Product();
        String title = transaction.getProductTitle();
        product.setTitle(title != null && !title.isEmpty() ? title : "Produs fără nume");
        if (transaction.getProductImageUrl() != null) {
            ArrayList<String> imageUrls = new ArrayList<>();
            imageUrls.add(transaction.getProductImageUrl());
            product.setImageUrls(imageUrls);
        }

        boolean isUserBuyer = currentUserId.equals(transaction.getBuyerId());
        String otherUserId = isUserBuyer ? transaction.getSellerId() : transaction.getBuyerId();

        db.collection("users")
                .document(otherUserId)
                .get()
                .addOnSuccessListener(userDoc -> {
                    String username = userDoc.exists() ? userDoc.getString("username") : "Utilizator necunoscut";
                    createTransactionWithDetails(transaction, product, username, transactionsByProduct, isUserBuyer);
                    onComplete.run();
                })
                .addOnFailureListener(e -> {
                    createTransactionWithDetails(transaction, product, "Utilizator necunoscut", transactionsByProduct, isUserBuyer);
                    onComplete.run();
                });
    }

    private void createTransactionWithDetails(TransactionModel transaction, Product product, String username,
                                              Map<String, TransactionWithDetails> transactionsByProduct, boolean isUserBuyer) {
        String lastMessage = transaction.getLastMessage();
        if (lastMessage == null || lastMessage.trim().isEmpty() ||
                lastMessage.equalsIgnoreCase("Ai început o conversație") ||
                lastMessage.equalsIgnoreCase("Conversație nouă") ||
                lastMessage.equalsIgnoreCase("Buna, doresc sa preiau produsul!") ||
                lastMessage.equalsIgnoreCase("Hello, I would like to take the product") ||
                lastMessage.equalsIgnoreCase("Salut, aș vrea să cumpăr produsul") ||
                lastMessage.equalsIgnoreCase("Hi, I want this product!")) {
            lastMessage = "Tap to see the messages";
        }

        TransactionWithDetails t = new TransactionWithDetails(
                transaction,
                product,
                username,
                lastMessage,
                transaction.getLastMessageTimestamp(),
                isUserBuyer,
                false,
                0
        );
        transactionsByProduct.put(transaction.getProductId(), t);
    }

    private void postProcessInbox(Map<String, TransactionWithDetails> transactionsByProduct) {
        if (getActivity() == null) return;
        getActivity().runOnUiThread(() -> {
            transactionsList.clear();
            transactionsList.addAll(transactionsByProduct.values());
            transactionsList.sort((t1, t2) -> Long.compare(t2.getLastMessageTimestamp(), t1.getLastMessageTimestamp()));
            adapter.notifyDataSetChanged();
            updateEmptyState();
            isLoading = false;
        });
    }

    private boolean isAcceptedOrCompleted(String status) {
        return "accepted".equals(status) || "completed".equals(status);
    }

    private void updateEmptyState() {
        if (getActivity() == null) return;

        getActivity().runOnUiThread(() -> {
            progressBar.setVisibility(View.GONE);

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
