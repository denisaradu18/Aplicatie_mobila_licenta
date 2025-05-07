package com.example.aplicatielicenta.notification;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import com.example.aplicatielicenta.transaction.TransactionChatActivity;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.example.aplicatielicenta.transaction.TransactionChatActivity;


import com.example.aplicatielicenta.R;
import com.example.aplicatielicenta.models.TransactionModel;
import com.example.aplicatielicenta.notification.NotificationModel;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;

import java.util.ArrayList;
import java.util.List;
public class NotificationActivity extends AppCompatActivity {
    private RecyclerView notificationsRecyclerView;
    private NotificationsAdapter adapter;
    private List<NotificationModel> notificationsList;
    private FirebaseFirestore db;
    private String currentUserId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_notification);

        notificationsRecyclerView = findViewById(R.id.recycler_notifications);


        db = FirebaseFirestore.getInstance();
        currentUserId = FirebaseAuth.getInstance().getCurrentUser().getUid();

        // Inițializează RecyclerView
        notificationsRecyclerView = findViewById(R.id.recycler_notifications);

        notificationsList = new ArrayList<>();
        adapter = new NotificationsAdapter(this, notificationsList, notification -> {
            // Gestionează click pe notificare
            handleNotificationClick(notification);
        });

        notificationsRecyclerView.setLayoutManager(new LinearLayoutManager(this));
        notificationsRecyclerView.setAdapter(adapter);

        loadNotifications();
    }

    private void loadNotifications() {
        db.collection("users")
                .document(currentUserId)
                .collection("notifications")
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .addSnapshotListener((value, error) -> {
                    if (error != null) {
                        Log.e("NotificationActivity", "Error loading notifications", error);
                        return;
                    }

                    notificationsList.clear();

                    if (value != null) {
                        for (DocumentSnapshot doc : value.getDocuments()) {
                            NotificationModel notification = doc.toObject(NotificationModel.class);
                            if (notification != null) {
                                notification.setNotificationId(doc.getId());
                                notificationsList.add(notification);
                            }
                        }
                        adapter.notifyDataSetChanged();
                    }
                });
    }

    private void handleNotificationClick(NotificationModel notification) {
        markNotificationAsRead(notification.getNotificationId());

        switch (notification.getType()) {
            case "feedback_request":
                if (Boolean.FALSE.equals(notification.getFeedbackProvided())) {
                    showFeedbackDialog(notification);
                }
                break;

            case "request":
                if (Boolean.FALSE.equals(notification.getRequestResponded())) {
                    showRequestDecisionDialog(notification); // ➕ adăugăm această metodă
                } else {
                    Toast.makeText(this, "You already responded to this request.", Toast.LENGTH_SHORT).show();
                }
                break;

            default:
                if (notification.getTransactionId() != null) {
                    openTransactionChat(notification.getTransactionId());
                }
                break;
        }
    }

    private void showRequestDecisionDialog(NotificationModel notification) {
        new AlertDialog.Builder(this)
                .setTitle("New Request")
                .setMessage(notification.getMessage() + "\n\nDo you want to accept this request?")

                .setPositiveButton("Accept", (dialog, which) -> {
                    acceptRequestAndOpenChat(notification);
                })
                .setNegativeButton("Decline", (dialog, which) -> {
                    // Marchează că s-a răspuns
                    db.collection("users")
                            .document(currentUserId)
                            .collection("notifications")
                            .document(notification.getNotificationId())
                            .update("requestResponded", true);
                    Toast.makeText(this, "You declined the request.", Toast.LENGTH_SHORT).show();
                })
                .show();
    }

    private void acceptRequestAndOpenChat(NotificationModel notification) {
        // Setează tranzacția ca acceptată
        db.collection("transactions")
                .document(notification.getTransactionId())
                .update("status", "accepted")
                .addOnSuccessListener(aVoid -> {
                    // Marchează notificarea ca „răspunsă”
                    db.collection("users")
                            .document(currentUserId)
                            .collection("notifications")
                            .document(notification.getNotificationId())
                            .update("requestResponded", true);

                    // Deschide chat-ul
                    openTransactionChat(notification.getTransactionId());
                });
    }


    private void showRequestDialog(NotificationModel notification) {
        new AlertDialog.Builder(this)
                .setTitle("New Request")
                .setMessage("Do you want to accept this request?")
                .setPositiveButton("Accept", (dialog, which) -> {
                    // Actualizează tranzacția în Firestore
                    db.collection("transactions")
                            .document(notification.getTransactionId())
                            .update("status", "accepted")
                            .addOnSuccessListener(unused -> {
                                // Trimite update și în notificare (pentru UI)
                                db.collection("users")
                                        .document(currentUserId)
                                        .collection("notifications")
                                        .document(notification.getNotificationId())
                                        .update("status", "accepted");

                                Toast.makeText(this, "Request accepted", Toast.LENGTH_SHORT).show();

                                // Deschide chat
                                openTransactionChat(notification.getTransactionId());
                            });
                })
                .setNegativeButton("Reject", (dialog, which) -> {
                    db.collection("transactions")
                            .document(notification.getTransactionId())
                            .update("status", "rejected");

                    db.collection("users")
                            .document(currentUserId)
                            .collection("notifications")
                            .document(notification.getNotificationId())
                            .update("status", "rejected");

                    Toast.makeText(this, "Request rejected", Toast.LENGTH_SHORT).show();
                })
                .setNeutralButton("Cancel", null)
                .show();
    }

    private void markNotificationAsRead(String notificationId) {
        db.collection("users")
                .document(currentUserId)
                .collection("notifications")
                .document(notificationId)
                .update("read", true);
    }

    private void showFeedbackDialog(NotificationModel notification) {
        // Va fi implementat în pasul următor
        FeedbackDialogFragment dialog = FeedbackDialogFragment.newInstance(
                notification.getTransactionId(),
                notification.getProductId(),
                notification.getUserRole(),
                notification.getNotificationId()
        );
        dialog.show(getSupportFragmentManager(), "FeedbackDialog");
    }

    private void openTransactionChat(String transactionId) {
        // Aici obții datele necesare și deschizi TransactionChatActivity
        db.collection("transactions")
                .document(transactionId)
                .get()
                .addOnSuccessListener(transactionDoc -> {
                    if (transactionDoc.exists()) {
                        TransactionModel transaction = transactionDoc.toObject(TransactionModel.class);
                        if (transaction != null) {
                            boolean isUserBuyer = currentUserId.equals(transaction.getBuyerId());
                            String receiverId = isUserBuyer ?
                                    transaction.getSellerId() : transaction.getBuyerId();

                            Intent intent = new Intent(this, TransactionChatActivity.class);
                            intent.putExtra("transactionId", transactionId);
                            intent.putExtra("receiverId", receiverId);
                            startActivity(intent);
                        }
                    }
                });
    }


}