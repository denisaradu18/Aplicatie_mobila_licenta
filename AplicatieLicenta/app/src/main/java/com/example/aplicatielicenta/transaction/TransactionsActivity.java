package com.example.aplicatielicenta.transaction;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.aplicatielicenta.R;
import com.example.aplicatielicenta.adapters.TransactionsAdapter;
import com.example.aplicatielicenta.models.BadgeManager;
import com.example.aplicatielicenta.models.MessageModel;
import com.example.aplicatielicenta.models.Product;
import com.example.aplicatielicenta.models.TransactionModel;
import com.example.aplicatielicenta.models.TransactionWithDetails;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

public class TransactionsActivity extends AppCompatActivity {
    private RecyclerView transactionsRecyclerView;
    private TextView emptyStateTextView;
    private TransactionsAdapter adapter;
    private List<TransactionWithDetails> transactionsList;

    private FirebaseFirestore db;
    private FirebaseAuth auth;
    private String currentUserId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_transaction);

        // Inițializare Firebase
        db = FirebaseFirestore.getInstance();
        auth = FirebaseAuth.getInstance();
        currentUserId = auth.getCurrentUser().getUid();


        // Inițializare UI
        transactionsRecyclerView = findViewById(R.id.transactionsRecyclerView);
        emptyStateTextView = findViewById(R.id.emptyStateTextView);

        // Configurare RecyclerView
        transactionsList = new ArrayList<>();
        adapter = new TransactionsAdapter(this, transactionsList, new TransactionsAdapter.OnTransactionClickListener() {
            @Override
            public void onTransactionClick(TransactionWithDetails transaction) {
                openTransactionChat(transaction);
            }
        });

        transactionsRecyclerView.setLayoutManager(new LinearLayoutManager(this));
        transactionsRecyclerView.setAdapter(adapter);

        loadTransactions();
    }

    private void loadTransactions() {
        db.collection("transactions")
                .whereArrayContains("participants", currentUserId)
                .orderBy("lastMessageTimestamp", Query.Direction.DESCENDING) // Sort by latest message
                .addSnapshotListener((querySnapshots, e) -> {
                    if (e != null) {
                        Log.e("TransactionsActivity", "Eroare la ascultarea tranzacțiilor", e);
                        return;
                    }

                    transactionsList.clear();

                    if (querySnapshots != null && !querySnapshots.isEmpty()) {
                        for (DocumentSnapshot doc : querySnapshots) {
                            TransactionModel transaction = doc.toObject(TransactionModel.class);
                            if (transaction != null) {
                                boolean isUserBuyer = currentUserId.equals(transaction.getBuyerId());
                                loadTransactionDetailsWithRealTimeUpdates(transaction, isUserBuyer);
                            }
                        }
                    } else {
                        updateEmptyState();
                    }
                });
    }
    // Adauga in metoda loadTransactionDetails din TransactionsActivity
    private void loadTransactionDetailsWithRealTimeUpdates(TransactionModel transaction, boolean isUserBuyer) {
        // First, load product and user info once
        db.collection("products").document(transaction.getProductId())
                .get()
                .addOnSuccessListener(productDoc -> {
                    if (productDoc.exists()) {
                        Product product = productDoc.toObject(Product.class);
                        String otherUserId = isUserBuyer ? transaction.getSellerId() : transaction.getBuyerId();

                        db.collection("users").document(otherUserId)
                                .get()
                                .addOnSuccessListener(userDoc -> {
                                    if (userDoc.exists()) {
                                        String otherUserName = userDoc.getString("name");

                                        // Set up real-time listener for messages
                                        db.collection("transactions")
                                                .document(transaction.getTransactionId())
                                                .collection("messages")
                                                .orderBy("timestamp", Query.Direction.DESCENDING)
                                                .limit(1) // Get just the latest message for efficiency
                                                .addSnapshotListener((latestMessageSnapshot, messageError) -> {
                                                    if (messageError != null) {
                                                        Log.e("TransactionsActivity", "Error listening to messages", messageError);
                                                        return;
                                                    }

                                                    // Now get the unread count in a separate query
                                                    getUnreadMessageCount(transaction.getTransactionId(), (unreadCount) -> {
                                                        String lastMessage = "";
                                                        long lastMessageTimestamp = transaction.getTimestamp();

                                                        // Process the latest message if available
                                                        if (latestMessageSnapshot != null && !latestMessageSnapshot.isEmpty()) {
                                                            DocumentSnapshot messageDoc = latestMessageSnapshot.getDocuments().get(0);
                                                            MessageModel message = messageDoc.toObject(MessageModel.class);

                                                            if (message != null) {
                                                                lastMessage = message.getMessage();
                                                                lastMessageTimestamp = message.getTimestamp();
                                                            }
                                                        }

                                                        // Create or update the transaction item
                                                        updateOrAddTransactionItem(
                                                                transaction,
                                                                product,
                                                                otherUserName,
                                                                lastMessage,
                                                                lastMessageTimestamp,
                                                                isUserBuyer,
                                                                unreadCount > 0,
                                                                unreadCount
                                                        );
                                                    });
                                                });
                                    }
                                });
                    }
                });


    }

    private void getUnreadMessageCount(String transactionId, Consumer<Integer> callback) {
        db.collection("transactions")
                .document(transactionId)
                .collection("messages")
                .whereEqualTo("receiverId", currentUserId)
                .whereEqualTo("read", false)
                .get()
                .addOnSuccessListener(querySnapshot -> {
                    int count = querySnapshot != null ? querySnapshot.size() : 0;
                    callback.accept(count);
                })
                .addOnFailureListener(e -> {
                    Log.e("TransactionsActivity", "Error counting unread messages", e);
                    callback.accept(0);
                });
    }
    private void openTransactionChat(TransactionWithDetails transaction) {
        // Determină cine este destinatarul (vânzătorul sau cumpărătorul)
        String receiverId = transaction.isUserBuyer() ?
                transaction.getTransaction().getSellerId() :
                transaction.getTransaction().getBuyerId();

        // Deschide activitatea de chat
        Intent intent = new Intent(this, TransactionChatActivity.class);
        intent.putExtra("transactionId", transaction.getTransaction().getTransactionId());
        intent.putExtra("receiverId", receiverId);
        startActivity(intent);
    }

    private void updateOrAddTransactionItem(
            TransactionModel transaction,
            Product product,
            String otherUserName,
            String lastMessage,
            long lastMessageTimestamp,
            boolean isUserBuyer,
            boolean hasUnread,
            int unreadCount) {

        // Create the transaction with details
        TransactionWithDetails transactionWithDetails = new TransactionWithDetails(
                transaction,
                product,
                otherUserName,
                lastMessage,
                lastMessageTimestamp,
                isUserBuyer,
                hasUnread,
                unreadCount
        );

        // Find if this transaction is already in our list
        int existingIndex = -1;
        for (int i = 0; i < transactionsList.size(); i++) {
            if (transactionsList.get(i).getTransaction().getTransactionId()
                    .equals(transaction.getTransactionId())) {
                existingIndex = i;
                break;
            }
        }

        // Update or add the transaction
        if (existingIndex >= 0) {
            transactionsList.set(existingIndex, transactionWithDetails);
        } else {
            transactionsList.add(transactionWithDetails);
        }

        // Sort the list by most recent message
        transactionsList.sort((t1, t2) ->
                Long.compare(t2.getLastMessageTimestamp(), t1.getLastMessageTimestamp()));

        // Update the UI
        adapter.notifyDataSetChanged();
        updateEmptyState();
        // ✅ Verifică dacă tranzacția e finalizată și utilizatorul e implicat
        if ("completed".equalsIgnoreCase(transaction.getStatus())
                && (currentUserId.equals(transaction.getBuyerId()) || currentUserId.equals(transaction.getSellerId()))) {
            BadgeManager.getInstance(this).incrementSuccessfulTrades();
        }

    }

    private void updateEmptyState() {
        if (transactionsList.isEmpty()) {
            emptyStateTextView.setVisibility(View.VISIBLE);
            transactionsRecyclerView.setVisibility(View.GONE);
        } else {
            emptyStateTextView.setVisibility(View.GONE);
            transactionsRecyclerView.setVisibility(View.VISIBLE);
        }
    }
}