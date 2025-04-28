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
import com.example.aplicatielicenta.transaction.TransactionUtils;
import com.example.aplicatielicenta.adapters.TransactionsAdapter;
import com.example.aplicatielicenta.models.MessageModel;
import com.example.aplicatielicenta.models.Product;
import com.example.aplicatielicenta.models.TransactionModel;
import com.example.aplicatielicenta.models.TransactionWithDetails;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.*;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class FragmentInbox extends Fragment {

    private static final String TAG = "FragmentInbox"; // Tag pentru logging
    private RecyclerView inboxRecyclerView;
    private TextView emptyInboxText;
    private TransactionsAdapter adapter;
    private List<TransactionWithDetails> transactionsList;
    private Set<String> loadedTransactionIds; // Pentru a evita duplicate

    private FirebaseFirestore db;
    private FirebaseAuth auth;
    private String currentUserId;
    private boolean isLoading = false; // Flag pentru a preveni încărcări simultane

    public FragmentInbox() {}

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_inbox, container, false);

        // Inițializare UI components
        inboxRecyclerView = view.findViewById(R.id.inboxRecyclerView);
        emptyInboxText = view.findViewById(R.id.emptyInboxText);

        // Inițializare Firebase
        db = FirebaseFirestore.getInstance();
        auth = FirebaseAuth.getInstance();
        if (auth.getCurrentUser() == null) {
            Log.e(TAG, "Utilizator neautentificat!");
            emptyInboxText.setText("Trebuie să fii autentificat pentru a vedea conversațiile");
            emptyInboxText.setVisibility(View.VISIBLE);
            inboxRecyclerView.setVisibility(View.GONE);
            return view;
        }

        currentUserId = auth.getCurrentUser().getUid();
        Log.d(TAG, "User curent ID: " + currentUserId);

        // Inițializare RecyclerView
        transactionsList = new ArrayList<>();
        loadedTransactionIds = new HashSet<>();
        adapter = new TransactionsAdapter(requireContext(), transactionsList, transaction -> {
            startActivity(TransactionUtils.openChatIntent(requireContext(), transaction));
        });

        inboxRecyclerView.setLayoutManager(new LinearLayoutManager(getContext()));
        inboxRecyclerView.setAdapter(adapter);

        emptyInboxText.setVisibility(View.VISIBLE);
        inboxRecyclerView.setVisibility(View.GONE);

        setupItemTouchHelper();

        loadInbox();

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
                                        loadedTransactionIds.remove(transactionId); // Eliminăm din set
                                        adapter.notifyItemRemoved(position);
                                        updateEmptyState();
                                        Log.d(TAG, "✅ Conversație ștearsă");
                                    })
                                    .addOnFailureListener(e -> {
                                        Log.e(TAG, "❌ Eroare la ștergere", e);
                                        adapter.notifyItemChanged(position); // readaugă în UI dacă eșuează
                                    });
                        })
                        .setNegativeButton("Anulează", (dialog, which) -> {
                            adapter.notifyItemChanged(position); // readaugă în UI dacă utilizatorul renunță
                        })
                        .setCancelable(false)
                        .show();
            }
        }).attachToRecyclerView(inboxRecyclerView);
    }

    private void loadInbox() {
        // Prevenim încărcări multiple simultane
        if (isLoading) {
            Log.d(TAG, "O încărcare este deja în curs, ignorăm apelul");
            return;
        }

        isLoading = true;
        Log.d(TAG, "Începe încărcarea conversațiilor pentru utilizatorul: " + currentUserId);

        // Resetăm lista și hash set-ul complet
        transactionsList.clear();
        loadedTransactionIds.clear();
        adapter.notifyDataSetChanged();

        db.collection("transactions")
                .whereArrayContains("participants", currentUserId)
                .get()
                .addOnSuccessListener(querySnapshots -> {
                    if (querySnapshots == null || querySnapshots.isEmpty()) {
                        Log.d(TAG, "Nu s-au găsit tranzacții");
                        updateEmptyState();
                        isLoading = false;
                        return;
                    }

                    Log.d(TAG, "S-au găsit " + querySnapshots.size() + " tranzacții");
                    List<TransactionModel> tempTransactions = new ArrayList<>();
                    for (DocumentSnapshot doc : querySnapshots) {
                        TransactionModel transaction = doc.toObject(TransactionModel.class);
                        if (transaction != null) {
                            tempTransactions.add(transaction);
                        }
                    }

                    if (tempTransactions.isEmpty()) {
                        updateEmptyState();
                        isLoading = false;
                        return;
                    }

                    // Folosim un contor pentru a ști când toate detaliile au fost încărcate
                    final int[] transactionsToLoad = {tempTransactions.size()};
                    final int[] transactionsLoaded = {0};

                    for (TransactionModel transaction : tempTransactions) {
                        boolean isUserBuyer = currentUserId.equals(transaction.getBuyerId());
                        loadConversationDetails(transaction, isUserBuyer, () -> {
                            transactionsLoaded[0]++;

                            // Când toate sunt încărcate, sortăm și actualizăm UI-ul
                            if (transactionsLoaded[0] == transactionsToLoad[0]) {
                                Log.d(TAG, "Toate detaliile tranzacțiilor au fost încărcate");

                                // Sortăm după timestamp
                                transactionsList.sort((t1, t2) ->
                                        Long.compare(t2.getLastMessageTimestamp(), t1.getLastMessageTimestamp()));

                                // Actualizăm UI-ul
                                if (getActivity() != null) {
                                    getActivity().runOnUiThread(() -> {
                                        adapter.notifyDataSetChanged();
                                        updateEmptyState();
                                        isLoading = false;
                                    });
                                } else {
                                    isLoading = false;
                                }
                            }
                        });
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Eroare la încărcarea tranzacțiilor", e);
                    updateEmptyState();
                    isLoading = false;
                });
    }

    // Adăugăm un callback pentru a ști când toate detaliile au fost încărcate
    private void loadConversationDetails(TransactionModel transaction, boolean isUserBuyer, Runnable onComplete) {
        // Verificăm dacă tranzacția este deja încărcată
        if (loadedTransactionIds.contains(transaction.getTransactionId())) {
            Log.d(TAG, "Tranzacția " + transaction.getTransactionId() + " este deja încărcată, o ignorăm");
            onComplete.run();
            return;
        }

        Log.d(TAG, "Încărcare detalii pentru tranzacția: " + transaction.getTransactionId());

        // Produs
        db.collection("products").document(transaction.getProductId()).get()
                .addOnSuccessListener(productDoc -> {
                    Product product = productDoc.toObject(Product.class);
                    if (product == null) {
                        Log.w(TAG, "Produsul nu a fost găsit: " + transaction.getProductId());
                        product = new Product(); // Creează un obiect gol pentru a evita NullPointerException
                        product.setTitle("Produs indisponibil");
                    }

                    final Product finalProduct = product;
                    String otherUserId = isUserBuyer ? transaction.getSellerId() : transaction.getBuyerId();

                    // Utilizator
                    db.collection("users").document(otherUserId).get()
                            .addOnSuccessListener(userDoc -> {
                                String otherUserName = userDoc.getString("username");
                                if (otherUserName == null || otherUserName.isEmpty()) {
                                    otherUserName = "Utilizator necunoscut";
                                    Log.w(TAG, "Nume utilizator negăsit pentru: " + otherUserId);
                                }

                                final String finalOtherUserName = otherUserName;

                                // Mesaje
                                db.collection("transactions").document(transaction.getTransactionId())
                                        .collection("messages")
                                        .orderBy("timestamp", Query.Direction.DESCENDING)
                                        .limit(20)
                                        .get()
                                        .addOnSuccessListener(messages -> {
                                            int unreadCount = 0;
                                            String lastMessage = "";
                                            long lastMessageTime = 0;

                                            if (!messages.isEmpty()) {
                                                Log.d(TAG, "S-au găsit " + messages.size() + " mesaje pentru tranzacția " + transaction.getTransactionId());

                                                for (DocumentSnapshot msgDoc : messages) {
                                                    MessageModel msg = msgDoc.toObject(MessageModel.class);
                                                    if (msg != null) {
                                                        if (lastMessage.isEmpty()) {
                                                            lastMessage = msg.getMessage();
                                                            lastMessageTime = msg.getTimestamp();
                                                        }
                                                        if (msg.getReceiverId().equals(currentUserId) && !msg.isRead()) {
                                                            unreadCount++;
                                                        }
                                                    }
                                                }
                                            } else {
                                                Log.d(TAG, "Nu există mesaje pentru tranzacția " + transaction.getTransactionId());
                                                lastMessage = "Conversație nouă";
                                                lastMessageTime = transaction.getTimestamp();
                                            }

                                            TransactionWithDetails transactionWithDetails = new TransactionWithDetails(
                                                    transaction, finalProduct, finalOtherUserName, lastMessage,
                                                    lastMessageTime, isUserBuyer, unreadCount > 0, unreadCount
                                            );

                                            // Adăugăm doar dacă nu este deja în listă (verificare suplimentară)
                                            if (!loadedTransactionIds.contains(transaction.getTransactionId())) {
                                                transactionsList.add(transactionWithDetails);
                                                loadedTransactionIds.add(transaction.getTransactionId());
                                                Log.d(TAG, "Adăugat tranzacția: " + transaction.getTransactionId());
                                            }

                                            // Notificăm că am terminat de încărcat această tranzacție
                                            onComplete.run();
                                        })
                                        .addOnFailureListener(e -> {
                                            Log.e(TAG, "Eroare la încărcarea mesajelor", e);
                                            onComplete.run(); // Trebuie să anunțăm terminarea încărcării chiar și în caz de eroare
                                        });
                            })
                            .addOnFailureListener(e -> {
                                Log.e(TAG, "Eroare la încărcarea utilizatorului: " + otherUserId, e);
                                onComplete.run();
                            });
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Eroare la încărcarea produsului: " + transaction.getProductId(), e);
                    onComplete.run();
                });
    }

    private void updateEmptyState() {
        if (transactionsList.isEmpty()) {
            Log.d(TAG, "Lista de tranzacții este goală, afișez mesajul empty state");
            emptyInboxText.setVisibility(View.VISIBLE);
            inboxRecyclerView.setVisibility(View.GONE);
        } else {
            Log.d(TAG, "Lista de tranzacții conține " + transactionsList.size() + " elemente");
            emptyInboxText.setVisibility(View.GONE);
            inboxRecyclerView.setVisibility(View.VISIBLE);
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        // Încărcăm din nou mesajele când utilizatorul revine la fragment
        loadInbox();
    }
}