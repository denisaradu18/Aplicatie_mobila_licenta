package com.example.aplicatielicenta.transaction;

import android.app.AlertDialog;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.example.aplicatielicenta.R;
import com.example.aplicatielicenta.adapters.ChatAdapter;
import com.example.aplicatielicenta.models.BadgeManager;
import com.example.aplicatielicenta.models.MessageModel;
import com.example.aplicatielicenta.models.Product;
import com.example.aplicatielicenta.models.TransactionModel;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class TransactionChatActivity extends AppCompatActivity {
    private RecyclerView chatRecyclerView;
    private EditText messageInput;
    private Button sendButton;
    private TextView productNameTextView, otherUserNameTextView;
    private ImageView productImageView;
    private ChatAdapter chatAdapter;
    private List<MessageModel> messageList;
    private FirebaseFirestore db;
    private FirebaseAuth auth;
    private String senderId, transactionId, receiverId, currentUserId;
    private TransactionModel transaction;
    private Product product;
    private String otherUserName;
    private Button completeTransactionButton;
    private boolean isUserSeller;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_transaction_chat);

        // Inițializare Firebase
        db = FirebaseFirestore.getInstance();
        auth = FirebaseAuth.getInstance();
        currentUserId = auth.getCurrentUser().getUid();

        // Obține date din Intent
        transactionId = getIntent().getStringExtra("transactionId");
        receiverId = getIntent().getStringExtra("receiverId");

        // Debugging log
        Log.d("TransactionChatActivity", "Received transactionId: " + transactionId);
        Log.d("TransactionChatActivity", "Received receiverId: " + receiverId);

        if (transactionId == null) {
            Toast.makeText(this, "Error: Missing transaction information", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        senderId = currentUserId;

        // Inițializare UI
        chatRecyclerView = findViewById(R.id.chatRecyclerView);
        messageInput = findViewById(R.id.messageInput);
        sendButton = findViewById(R.id.sendButton);
        productNameTextView = findViewById(R.id.productNameTextView);
        otherUserNameTextView = findViewById(R.id.otherUserNameTextView);
        productImageView = findViewById(R.id.productImageView);
        completeTransactionButton = findViewById(R.id.completeTransactionButton);


        setupRecyclerView();

        // Încarcă datele tranzacției
        loadTransactionData();
        completeTransactionButton.setOnClickListener(v -> completeTransaction());


        sendButton.setOnClickListener(v -> {
            String messageText = messageInput.getText().toString().trim();
            if (!messageText.isEmpty()) {
                sendMessage(messageText);
            } else {
                Toast.makeText(this, "Nu poți trimite un mesaj gol!", Toast.LENGTH_SHORT).show();
            }
        });
        markMessagesAsRead(transactionId);

    }


    private void markMessagesAsRead(String transactionId) {
        db.collection("transactions")
                .document(transactionId)
                .collection("messages")
                .whereEqualTo("receiverId", currentUserId)
                .whereEqualTo("read", false)
                .get()
                .addOnSuccessListener(querySnapshots -> {
                    for (DocumentSnapshot doc : querySnapshots) {
                        doc.getReference().update("read", true);
                    }
                });
    }

    private void setupRecyclerView() {
        messageList = new ArrayList<>();
        LinearLayoutManager layoutManager = new LinearLayoutManager(this);
        layoutManager.setStackFromEnd(true);

        chatRecyclerView.setLayoutManager(layoutManager);
        chatAdapter = new ChatAdapter(this, messageList, currentUserId);
        chatRecyclerView.setAdapter(chatAdapter);
    }

    private void loadTransactionData() {
        db.collection("transactions").document(transactionId)
                .get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (documentSnapshot.exists()) {
                        transaction = documentSnapshot.toObject(TransactionModel.class);

                        if (transaction != null) {
                            isUserSeller = currentUserId.equals(transaction.getSellerId());

                            // Show completion button only for the seller and only if status is "accepted"
                            String status = transaction.getStatus();
                            if (isUserSeller && "accepted".equals(status)) {
                                completeTransactionButton.setVisibility(View.VISIBLE);
                            } else {
                                completeTransactionButton.setVisibility(View.GONE);
                            }

                            // Încarcă datele produsului
                            loadProductData();

                            // Încarcă datele utilizatorului
                            loadOtherUserData();

                            // Încarcă mesajele
                            loadTransactionMessages();
                        }
                    } else {
                        Toast.makeText(this, "Error: Transaction not found", Toast.LENGTH_SHORT).show();
                        finish();
                    }
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(this, "Error loading transaction data", Toast.LENGTH_SHORT).show();
                    finish();
                });
    }

    private void loadProductData() {
        db.collection("products").document(transaction.getProductId())
                .get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (documentSnapshot.exists()) {
                        product = documentSnapshot.toObject(Product.class);

                        if (product != null) {
                            productNameTextView.setText(product.getTitle());

                            // Încarcă imaginea produsului
                            if (product.getImageUrls() != null && !product.getImageUrls().isEmpty()) {
                                Glide.with(this)
                                        .load(product.getImageUrls().get(0))
                                        .centerCrop()
                                        .into(productImageView);
                            } else {
                                // Setează o imagine placeholder dacă nu există imagine
                                productImageView.setImageResource(R.drawable.placeholder_image);
                            }
                        }
                    }
                });
    }

    private void loadOtherUserData() {
        db.collection("users").document(receiverId)
                .get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (documentSnapshot.exists()) {
                        otherUserName = documentSnapshot.getString("username");
                        otherUserNameTextView.setText(otherUserName);
                    }
                });
    }

    private void loadTransactionMessages() {
        db.collection("transactions")
                .document(transactionId)
                .collection("messages")
                .orderBy("timestamp", Query.Direction.ASCENDING)
                .addSnapshotListener((queryDocumentSnapshots, e) -> {
                    if (e != null) {
                        Log.e("TransactionChatActivity", "❌ Eroare la încărcarea mesajelor!", e);
                        return;
                    }


                    messageList.clear();

                    if (queryDocumentSnapshots != null) {
                        for (DocumentSnapshot doc : queryDocumentSnapshots.getDocuments()) {
                            MessageModel message = doc.toObject(MessageModel.class);
                            if (message != null) {
                                messageList.add(message);

                                // Dacă mesajul este primit și necitit, marchează-l ca citit
                                if (message.getReceiverId().equals(currentUserId) && !message.isRead()) {
                                    doc.getReference().update("read", true);
                                }
                            }
                        }

                        // 🔄 actualizează UI
                        chatAdapter.notifyDataSetChanged();
                        chatRecyclerView.scrollToPosition(messageList.size() - 1);
                    }

                });
    }

    public void sendMessage(String messageText) {
        if (messageText.isEmpty()) {
            Log.e("TransactionChatActivity", "⚠️ Mesajul este gol, nu se poate trimite.");
            return;
        }

        if (transactionId == null || receiverId == null) {
            Log.e("TransactionChatActivity", "⚠️ transactionId sau receiverId este null!");
            return;
        }

        String messageId = db.collection("transactions")
                .document(transactionId)
                .collection("messages")
                .document()
                .getId();

        MessageModel message = new MessageModel(senderId, receiverId, messageText, System.currentTimeMillis());
        message.setRead(false); // ✅ AICI setezi că mesajul NU este citit

        // 🔥 Verificăm întâi dacă tranzacția există
        db.collection("transactions")
                .document(transactionId)
                .get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (documentSnapshot.exists()) {
                        // TRANZACȚIA EXISTĂ -> continuăm normal

                        db.collection("transactions")
                                .document(transactionId)
                                .collection("messages")
                                .document(messageId)
                                .set(message)
                                .addOnSuccessListener(aVoid -> {
                                    Log.d("TransactionChatActivity", "✅ Mesaj trimis cu succes!");
                                    messageInput.setText("");

                                    updateTransactionTimestamp();

                                    // 🔥 Verificăm dacă receiverId are token
                                    db.collection("users").document(receiverId)
                                            .get()
                                            .addOnSuccessListener(documentSnapshotReceiver -> {
                                                if (documentSnapshotReceiver.exists() && documentSnapshotReceiver.contains("fcmToken")) {
                                                    String receiverToken = documentSnapshotReceiver.getString("fcmToken");

                                                    Log.d("TransactionChatActivity", "🔔 Trimit notificare către token: " + receiverToken);

                                                    Map<String, Object> notification = new HashMap<>();
                                                    notification.put("token", receiverToken);
                                                    notification.put("message", messageText);
                                                    notification.put("senderId", senderId);
                                                    notification.put("transactionId", transactionId);
                                                    notification.put("timestamp", System.currentTimeMillis());
                                                    notification.put("processed", false);

                                                    db.collection("notifications")
                                                            .add(notification)
                                                            .addOnSuccessListener(docRef -> {
                                                                Log.d("TransactionChatActivity", "✅ Notificare salvată în Firestore.");
                                                            })
                                                            .addOnFailureListener(e -> {
                                                                Log.e("TransactionChatActivity", "❌ Eroare la salvarea notificării", e);
                                                            });

                                                } else {
                                                    Log.e("TransactionChatActivity", "❌ Nu am găsit fcmToken pentru receiverId: " + receiverId);
                                                }
                                            })
                                            .addOnFailureListener(e -> {
                                                Log.e("TransactionChatActivity", "❌ Eroare la obținerea token-ului", e);
                                            });

                                })
                                .addOnFailureListener(e -> {
                                    Log.e("TransactionChatActivity", "❌ Eroare la trimiterea mesajului", e);
                                });

                    } else {
                        Log.e("TransactionChatActivity", "❌ Tranzacția nu există! Nu putem trimite mesaj.");
                        Toast.makeText(this, "Tranzacția nu mai există!", Toast.LENGTH_SHORT).show();
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e("TransactionChatActivity", "❌ Eroare la verificarea tranzacției: " + e.getMessage());
                    Toast.makeText(this, "Eroare la verificarea tranzacției!", Toast.LENGTH_SHORT).show();
                });
    }

    private void updateTransactionTimestamp() {
        Map<String, Object> updates = new HashMap<>();
        updates.put("lastMessageTimestamp", System.currentTimeMillis());

        db.collection("transactions").document(transactionId)
                .update(updates)
                .addOnSuccessListener(aVoid ->
                        Log.d("TransactionChatActivity", "Timestamp actualizat cu succes"))
                .addOnFailureListener(e ->
                        Log.e("TransactionChatActivity", "Eroare la actualizarea timestamp", e));
    }

    private void sendNotificationToReceiver(String receiverId, String messageText) {
        db.collection("users").document(receiverId)
                .get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (documentSnapshot.exists() && documentSnapshot.contains("fcmToken")) {
                        String receiverToken = documentSnapshot.getString("fcmToken");
                        sendFCMNotification(receiverToken, messageText);
                    }
                });
    }

    private void completeTransaction() {
        new AlertDialog.Builder(this)
                .setTitle("Complete Transaction")
                .setMessage("Are you sure you want to mark this transaction as completed?")
                .setPositiveButton("Yes", (dialog, which) -> {
                    // Update transaction status to completed
                    db.collection("transactions")
                            .document(transactionId)
                            .update("status", "completed",
                                    "completedAt", System.currentTimeMillis())
                            .addOnSuccessListener(unused -> {
                                Toast.makeText(this, "Transaction completed!", Toast.LENGTH_SHORT).show();
                                completeTransactionButton.setVisibility(View.GONE);
                                BadgeManager.getInstance(getApplicationContext()).incrementSuccessfulTrades();
                                if (currentUserId.equals(transaction.getSellerId())) {
                                    BadgeManager.getInstance(getApplicationContext()).incrementSharedPosts();
                                }
                                // Create feedback notifications for both users
                                createFeedbackNotification(transaction.getBuyerId(), "buyer");
                                createFeedbackNotification(transaction.getSellerId(), "seller");


                                Map<String, Object> notification = new HashMap<>();
                                notification.put("title", "Transaction Completed");
                                notification.put("message", "The seller has marked your transaction as completed");
                                notification.put("timestamp", System.currentTimeMillis());
                                notification.put("type", "info");
                                notification.put("fromUserId", currentUserId);
                                notification.put("transactionId", transactionId);

                                db.collection("users")
                                        .document(transaction.getBuyerId())
                                        .collection("notifications")
                                        .add(notification);
                            })
                            .addOnFailureListener(e -> {
                                Toast.makeText(this, "Error completing transaction", Toast.LENGTH_SHORT).show();
                            });
                })
                .setNegativeButton("No", null)
                .show();
    }

    private void createFeedbackNotification(String userId, String userRole) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();

        // Obține ID-ul celuilalt utilizator implicat în tranzacție
        String otherUserId = "buyer".equals(userRole)
                ? transaction.getSellerId()
                : transaction.getBuyerId();

        Log.d("TransactionChatActivity", "Creating feedback for userId: " + userId +
                ", other user is: " + otherUserId);

        // Obține numele produsului
        String productTitle = (product != null && product.getTitle() != null)
                ? product.getTitle()
                : "your product";

        // Mai întâi obține numele utilizatorului, apoi creează notificarea
        db.collection("users").document(otherUserId)
                .get()
                .addOnSuccessListener(userDoc -> {
                    String otherUserName = null;
                    if (userDoc.exists()) {
                        otherUserName = userDoc.getString("username");
                        Log.d("TransactionChatActivity", "Retrieved other user name: " + otherUserName);
                    } else {
                        Log.w("TransactionChatActivity", "Other user document doesn't exist");
                    }

                    // Creează notificarea doar după ce ai încercat să obții numele utilizatorului
                    createAndSaveNotification(userId, userRole, otherUserId, productTitle, otherUserName);
                })
                .addOnFailureListener(e -> {
                    Log.e("TransactionChatActivity", "Error getting other user details", e);
                    // Creează notificarea fără numele utilizatorului în caz de eroare
                    createAndSaveNotification(userId, userRole, otherUserId, productTitle, null);
                });
    }

    private void createAndSaveNotification(String userId, String userRole, String otherUserId,
                                           String productTitle, String otherUserName) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();

        // Construiește structura de notificare
        Map<String, Object> feedbackNotification = new HashMap<>();
        feedbackNotification.put("title", "Please leave feedback");
        feedbackNotification.put("timestamp", System.currentTimeMillis());
        feedbackNotification.put("type", "feedback_request");
        feedbackNotification.put("transactionId", transaction.getTransactionId());
        feedbackNotification.put("productId", transaction.getProductId());
        feedbackNotification.put("userRole", userRole);
        feedbackNotification.put("otherUserId", otherUserId);
        feedbackNotification.put("read", false);
        feedbackNotification.put("feedbackProvided", false);

        // Adaugă numele utilizatorului ca câmp separat, chiar dacă este null
        // pentru depanare ulterioară
        feedbackNotification.put("otherUserName", otherUserName);

        // Construiește mesajul în funcție de existența numelui utilizatorului
        String message;
        if (otherUserName != null && !otherUserName.isEmpty()) {
            message = "Leave feedback for your transaction with " + otherUserName +
                    " on \"" + productTitle + "\"";
            Log.d("TransactionChatActivity", "Creating message with user name: " + message);
        } else {
            message = "Leave feedback for your transaction on \"" + productTitle + "\"";
            Log.d("TransactionChatActivity", "Creating message without user name: " + message);
        }
        feedbackNotification.put("message", message);

        // Salvează notificarea în Firestore
        db.collection("users")
                .document(userId)
                .collection("notifications")
                .add(feedbackNotification)
                .addOnSuccessListener(documentReference -> {
                    Log.d("TransactionChatActivity", "Feedback notification saved successfully");

                    // Cod pentru notificare push dacă dorești
                    sendPushNotificationIfPossible(userId, feedbackNotification);
                })
                .addOnFailureListener(e -> {
                    Log.e("TransactionChatActivity", "Failed to save feedback notification", e);
                });
    }

    private void sendPushNotificationIfPossible(String userId, Map<String, Object> notification) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();

        db.collection("users").document(userId)
                .get()
                .addOnSuccessListener(doc -> {
                    if (doc.exists() && doc.contains("fcmToken")) {
                        String token = doc.getString("fcmToken");
                        if (token != null && !token.isEmpty()) {
                            Map<String, Object> pushNotification = new HashMap<>();
                            pushNotification.put("token", token);
                            pushNotification.put("title", "Please leave feedback");
                            pushNotification.put("message", notification.get("message"));
                            pushNotification.put("type", "feedback_request");
                            pushNotification.put("transactionId", notification.get("transactionId"));
                            pushNotification.put("timestamp", System.currentTimeMillis());
                            pushNotification.put("processed", false);

                            db.collection("notifications").add(pushNotification)
                                    .addOnSuccessListener(ref -> {
                                        Log.d("TransactionChatActivity", "Push notification created");
                                    })
                                    .addOnFailureListener(e -> {
                                        Log.e("TransactionChatActivity", "Failed to create push notification", e);
                                    });
                        }
                    }
                });
    }
    private void sendFCMNotification(String receiverToken, String messageText) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();

        Map<String, Object> notification = new HashMap<>();
        notification.put("token", receiverToken);
        notification.put("message", messageText);
        notification.put("senderId", FirebaseAuth.getInstance().getCurrentUser().getUid());
        notification.put("transactionId", transactionId);
        notification.put("timestamp", System.currentTimeMillis());
        notification.put("processed", false);

        db.collection("notifications").add(notification)
                .addOnSuccessListener(documentReference ->
                        Log.d("TransactionChatActivity", "✅ Notificare adăugată pentru procesare"))
                .addOnFailureListener(e ->
                        Log.e("TransactionChatActivity", "❌ Eroare la salvarea notificării", e));
    }
}

