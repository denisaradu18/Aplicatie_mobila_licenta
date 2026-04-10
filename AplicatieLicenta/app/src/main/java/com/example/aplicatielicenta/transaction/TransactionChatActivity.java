package com.example.aplicatielicenta.transaction;

import android.app.AlertDialog;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.PopupMenu;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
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
import com.example.aplicatielicenta.transaction.TransactionUtils;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.WriteBatch;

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
    private ImageButton optionsButton;
    private boolean isUserSeller;
    private static final int PAGE_SIZE = 30;
    private DocumentSnapshot lastVisible = null;
    private boolean isLoadingMessages = false;
    private boolean allMessagesLoaded = false;
    private ProgressBar loadingProgressBar;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_transaction_chat);

        db = FirebaseFirestore.getInstance();
        auth = FirebaseAuth.getInstance();
        currentUserId = auth.getCurrentUser().getUid();

        transactionId = getIntent().getStringExtra("transactionId");
        receiverId = getIntent().getStringExtra("receiverId");

        Log.d("TransactionChatActivity", "Received transactionId: " + transactionId);
        Log.d("TransactionChatActivity", "Received receiverId: " + receiverId);

        if (transactionId == null) {
            Toast.makeText(this, "Error: Missing transaction information", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        if (receiverId == null) {
            Log.w("TransactionChatActivity", "receiverId not provided, will determine from transaction");
        }

        senderId = currentUserId;
        chatRecyclerView = findViewById(R.id.chatRecyclerView);
        messageInput = findViewById(R.id.messageInput);
        sendButton = findViewById(R.id.sendButton);
        productNameTextView = findViewById(R.id.productNameTextView);
        otherUserNameTextView = findViewById(R.id.otherUserNameTextView);
        productImageView = findViewById(R.id.productImageView);
        completeTransactionButton = findViewById(R.id.completeTransactionButton);
        optionsButton = findViewById(R.id.optionsButton);
        loadingProgressBar = findViewById(R.id.loadingProgressBar);

        setupRecyclerView();

        loadTransactionData();
        completeTransactionButton.setOnClickListener(v -> completeTransaction());
        sendButton.setOnClickListener(v -> {
            String messageText = messageInput.getText().toString().trim();
            if (!messageText.isEmpty()) {
                sendMessage(messageText);
            } else {
                Toast.makeText(this, "You cannot send an empty message!", Toast.LENGTH_SHORT).show();
            }
        });
        markMessagesAsRead(transactionId);

    }

    private void showLoading(boolean isLoading) {
        if (loadingProgressBar != null) {
            loadingProgressBar.setVisibility(isLoading ? View.VISIBLE : View.GONE);
        }
        sendButton.setEnabled(!isLoading);
        completeTransactionButton.setEnabled(!isLoading);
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

        chatRecyclerView.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                super.onScrolled(recyclerView, dx, dy);

                if (dy < 0) {
                    LinearLayoutManager layoutManager = (LinearLayoutManager) recyclerView.getLayoutManager();
                    if (layoutManager != null &&
                            !isLoadingMessages &&
                            !allMessagesLoaded &&
                            layoutManager.findFirstVisibleItemPosition() < 3) {
                        loadMoreMessages();
                    }
                }
            }
        });
    }

    private void loadTransactionData() {
        db.collection("transactions").document(transactionId)
                .get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (documentSnapshot.exists()) {
                        transaction = documentSnapshot.toObject(TransactionModel.class);

                        if (transaction != null) {
                            isUserSeller = currentUserId.equals(transaction.getSellerId());

                            String status = transaction.getStatus();
                            if (isUserSeller && "accepted".equals(status)) {
                                completeTransactionButton.setVisibility(View.VISIBLE);
                            } else {
                                completeTransactionButton.setVisibility(View.GONE);
                            }

                            setupOptionsMenu(status);

                            loadProductData();
                            loadOtherUserData();
                            loadInitialMessages();
                            updateChatUIForStatus();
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

    private void updateChatUIForStatus() {
        if (transaction != null && "cancelled".equals(transaction.getStatus())) {
            messageInput.setEnabled(false);
            sendButton.setEnabled(false);
            messageInput.setHint("Transaction cancelled");
        } else {
            messageInput.setEnabled(true);
            sendButton.setEnabled(true);
            messageInput.setHint("Type a message…");
        }
    }

    private void loadProductData() {
        db.collection("products").document(transaction.getProductId())
                .get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (documentSnapshot.exists()) {
                        product = documentSnapshot.toObject(Product.class);

                        if (product != null) {
                            productNameTextView.setText(product.getTitle());

                            if (product.getImageUrls() != null && !product.getImageUrls().isEmpty()) {
                                Glide.with(this)
                                        .load(product.getImageUrls().get(0))
                                        .centerCrop()
                                        .into(productImageView);
                            } else {
                                productImageView.setImageResource(R.drawable.placeholder_image);
                            }
                        }
                    }
                });
    }

    private void loadOtherUserData() {
        String userIdToLoad = receiverId;
        if (userIdToLoad == null && transaction != null) {
            userIdToLoad = currentUserId.equals(transaction.getBuyerId()) ?
                    transaction.getSellerId() : transaction.getBuyerId();
            receiverId = userIdToLoad;
            Log.d("TransactionChatActivity", "Determined receiverId from transaction: " + receiverId);
        }

        if (userIdToLoad == null) {
            Log.e("TransactionChatActivity", "Cannot load other user data: receiverId is null");
            return;
        }
        final String finalUserIdToLoad = userIdToLoad;
        db.collection("users").document(finalUserIdToLoad)
                .get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (documentSnapshot.exists()) {
                        otherUserName = documentSnapshot.getString("username");
                        otherUserNameTextView.setText(otherUserName);
                    } else {
                        Log.w("TransactionChatActivity", "User document does not exist for ID: " + finalUserIdToLoad);
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e("TransactionChatActivity", "Error loading user data for ID: " + finalUserIdToLoad, e);
                });
    }

    private void loadInitialMessages() {
        if (isLoadingMessages) return;
        isLoadingMessages = true;
        showLoading(true);

        db.collection("transactions")
                .document(transactionId)
                .collection("messages")
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .limit(PAGE_SIZE)
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    if (queryDocumentSnapshots.isEmpty()) {
                        allMessagesLoaded = true;
                        showLoading(false);
                        isLoadingMessages = false;
                        return;
                    }
                    lastVisible = queryDocumentSnapshots.getDocuments()
                            .get(queryDocumentSnapshots.size() - 1);

                    if (queryDocumentSnapshots.size() < PAGE_SIZE) {
                        allMessagesLoaded = true;
                    }

                    messageList.clear();
                    List<String> unreadMessageIds = new ArrayList<>();

                    for (DocumentSnapshot doc : queryDocumentSnapshots) {
                        MessageModel message = doc.toObject(MessageModel.class);
                        if (message != null) {
                            messageList.add(0, message);
                            if (message.getReceiverId().equals(currentUserId) && !message.isRead()) {
                                unreadMessageIds.add(doc.getId());
                            }
                        }
                    }
                    if (!unreadMessageIds.isEmpty()) {
                        batchUpdateReadStatus(unreadMessageIds);
                    }

                    chatAdapter.notifyDataSetChanged();
                    setupMessageListener();
                    showLoading(false);
                    isLoadingMessages = false;
                    chatRecyclerView.post(() -> {
                        if (!messageList.isEmpty()) {
                            chatRecyclerView.scrollToPosition(messageList.size() - 1);
                        }
                    });
                })
                .addOnFailureListener(e -> {
                    Log.e("TransactionChatActivity", "Error loading messages", e);
                    showLoading(false);
                    isLoadingMessages = false;
                    Toast.makeText(this, "Failed to load messages", Toast.LENGTH_SHORT).show();
                });
    }

    private void loadMoreMessages() {
        if (isLoadingMessages || allMessagesLoaded || lastVisible == null) return;

        isLoadingMessages = true;
        showLoading(true);

        db.collection("transactions")
                .document(transactionId)
                .collection("messages")
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .startAfter(lastVisible)
                .limit(PAGE_SIZE)
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    if (queryDocumentSnapshots.isEmpty()) {
                        allMessagesLoaded = true;
                        showLoading(false);
                        isLoadingMessages = false;
                        return;
                    }

                    lastVisible = queryDocumentSnapshots.getDocuments()
                            .get(queryDocumentSnapshots.size() - 1);

                    if (queryDocumentSnapshots.size() < PAGE_SIZE) {
                        allMessagesLoaded = true;
                    }
                    int originalSize = messageList.size();
                    List<String> unreadMessageIds = new ArrayList<>();

                    for (DocumentSnapshot doc : queryDocumentSnapshots) {
                        MessageModel message = doc.toObject(MessageModel.class);
                        if (message != null) {
                            messageList.add(0, message);
                            if (message.getReceiverId().equals(currentUserId) && !message.isRead()) {
                                unreadMessageIds.add(doc.getId());
                            }
                        }
                    }
                    if (!unreadMessageIds.isEmpty()) {
                        batchUpdateReadStatus(unreadMessageIds);
                    }

                    chatAdapter.notifyItemRangeInserted(0, queryDocumentSnapshots.size());

                    showLoading(false);
                    isLoadingMessages = false;
                })
                .addOnFailureListener(e -> {
                    Log.e("TransactionChatActivity", "Error loading more messages", e);
                    showLoading(false);
                    isLoadingMessages = false;
                });
    }

    private void setupMessageListener() {
        db.collection("transactions")
                .document(transactionId)
                .collection("messages")
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .limit(1)
                .addSnapshotListener((snapshots, e) -> {
                    if (e != null) {
                        Log.e("TransactionChatActivity", "Listen failed.", e);
                        return;
                    }

                    if (snapshots != null && !snapshots.isEmpty()) {
                        DocumentSnapshot doc = snapshots.getDocuments().get(0);
                        MessageModel message = doc.toObject(MessageModel.class);

                        if (message != null) {
                            boolean isNewMessage = true;
                            if (!messageList.isEmpty()) {
                                for (int i = Math.max(0, messageList.size() - 3); i < messageList.size(); i++) {
                                    MessageModel existingMessage = messageList.get(i);
                                    if (existingMessage.getTimestamp() == message.getTimestamp() &&
                                            existingMessage.getSenderId().equals(message.getSenderId()) &&
                                            existingMessage.getMessage().equals(message.getMessage())) {
                                        isNewMessage = false;
                                        break;
                                    }
                                }
                            }

                            if (isNewMessage) {
                                messageList.add(message);
                                chatAdapter.notifyItemInserted(messageList.size() - 1);

                                if (!message.getSenderId().equals("system") &&
                                        message.getReceiverId().equals(currentUserId) && !message.isRead()) {
                                    doc.getReference().update("read", true);
                                }
                                chatRecyclerView.smoothScrollToPosition(messageList.size() - 1);
                            }
                        }
                    }
                });
    }

    private void batchUpdateReadStatus(List<String> messageIds) {
        if (messageIds.isEmpty()) return;

        WriteBatch batch = db.batch();

        for (String messageId : messageIds) {
            batch.update(
                    db.collection("transactions")
                            .document(transactionId)
                            .collection("messages")
                            .document(messageId),
                    "read", true
            );
        }

        batch.commit()
                .addOnSuccessListener(aVoid ->
                        Log.d("TransactionChatActivity", "Batch marked " + messageIds.size() + " messages as read"))
                .addOnFailureListener(e ->
                        Log.e("TransactionChatActivity", "Error batch updating read status", e));
    }

    public void sendMessage(String messageText) {
        if (transaction != null && "cancelled".equals(transaction.getStatus())) {
            Toast.makeText(this, "This transaction has been cancelled. You cannot send further messages!", Toast.LENGTH_SHORT).show();
            return;
        }

        if (messageText.isEmpty()) {
            Log.e("TransactionChatActivity", "Message is empty, cannot send.");
            return;
        }

        if (transactionId == null) {
            Log.e("TransactionChatActivity", "transactionId is null!");
            return;
        }

        if (receiverId == null && transaction != null) {
            receiverId = currentUserId.equals(transaction.getBuyerId()) ?
                    transaction.getSellerId() : transaction.getBuyerId();
            Log.d("TransactionChatActivity", "Determined receiverId from transaction: " + receiverId);
        }

        if (receiverId == null) {
            Log.e("TransactionChatActivity", "Cannot determine receiverId!");
            Toast.makeText(this, "Cannot determine the recipient of the message", Toast.LENGTH_SHORT).show();
            return;
        }

        String messageId = db.collection("transactions")
                .document(transactionId)
                .collection("messages")
                .document()
                .getId();

        MessageModel message = new MessageModel(senderId, receiverId, messageText, System.currentTimeMillis());
        message.setRead(false);
        db.collection("transactions")
                .document(transactionId)
                .get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (documentSnapshot.exists()) {

                        db.collection("transactions")
                                .document(transactionId)
                                .collection("messages")
                                .document(messageId)
                                .set(message)
                                .addOnSuccessListener(aVoid -> {
                                    Log.d("TransactionChatActivity", "Message sent successfully!");
                                    messageInput.setText("");

                                    updateTransactionTimestamp();

                                    db.collection("users").document(receiverId)
                                            .get()
                                            .addOnSuccessListener(documentSnapshotReceiver -> {
                                                if (documentSnapshotReceiver.exists() && documentSnapshotReceiver.contains("fcmToken")) {
                                                    String receiverToken = documentSnapshotReceiver.getString("fcmToken");

                                                    Log.d("TransactionChatActivity", "Sending notification to token: " + receiverToken);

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
                                                                Log.d("TransactionChatActivity", "Notification saved in Firestore.");
                                                            })
                                                            .addOnFailureListener(e -> {
                                                                Log.e("TransactionChatActivity", "Error saving notification", e);
                                                            });

                                                } else {
                                                    Log.e("TransactionChatActivity", "No fcmToken found for receiverId: " + receiverId);
                                                }
                                            })
                                            .addOnFailureListener(e -> {
                                                Log.e("TransactionChatActivity", "Error getting token", e);
                                            });

                                })
                                .addOnFailureListener(e -> {
                                    Log.e("TransactionChatActivity", "Error sending message", e);
                                });

                    } else {
                        Log.e("TransactionChatActivity", "Transaction does not exist! Cannot send message.");
                        Toast.makeText(this, "Transaction no longer exists!", Toast.LENGTH_SHORT).show();
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e("TransactionChatActivity", "Error checking transaction: " + e.getMessage());
                    Toast.makeText(this, "Error checking transaction!", Toast.LENGTH_SHORT).show();
                });
    }

    private void updateTransactionTimestamp() {
        Map<String, Object> updates = new HashMap<>();
        updates.put("lastMessageTimestamp", System.currentTimeMillis());

        db.collection("transactions").document(transactionId)
                .update(updates)
                .addOnSuccessListener(aVoid ->
                        Log.d("TransactionChatActivity", "Timestamp updated successfully"))
                .addOnFailureListener(e ->
                        Log.e("TransactionChatActivity", "Error updating timestamp", e));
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
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Complete Transaction")
                .setMessage("Are you sure you want to mark this transaction as completed?")
                .setPositiveButton("Yes", (dialog1, which) -> {
                    db.collection("transactions")
                            .document(transactionId)
                            .update("status", "completed",
                                    "completedAt", System.currentTimeMillis())
                            .addOnSuccessListener(unused -> {
                                Toast.makeText(this, "Transaction completed!", Toast.LENGTH_SHORT).show();
                                completeTransactionButton.setVisibility(View.GONE);
                                if (currentUserId.equals(transaction.getSellerId())) {
                                    BadgeManager.getInstance(getApplicationContext()).incrementSharedPosts();
                                }
                                BadgeManager.getInstance(getApplicationContext()).incrementSuccessfulTrades();

                                createFeedbackNotification(transaction.getBuyerId(), "buyer");
                                createFeedbackNotification(transaction.getSellerId(), "seller");

                                if (receiverId == null) {
                                    receiverId = currentUserId.equals(transaction.getBuyerId()) ?
                                            transaction.getSellerId() : transaction.getBuyerId();
                                    Log.d("TransactionChatActivity", "Updated receiverId in completeTransaction: " + receiverId);
                                }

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
                                        .add(notification)
                                        .addOnSuccessListener(documentReference -> {
                                            Log.d("TransactionChatActivity", "Notification sent to other user");
                                        })
                                        .addOnFailureListener(e -> {
                                            Log.e("TransactionChatActivity", "Failed to send notification", e);
                                        });
                            })
                            .addOnFailureListener(e -> {
                                Toast.makeText(this, "Error completing transaction", Toast.LENGTH_SHORT).show();
                            });
                })
                .setNegativeButton("No", null)
                .create();

        dialog.setOnShowListener(dialogInterface -> {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(getResources().getColor(R.color.eco_text_primary));
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setTextColor(getResources().getColor(R.color.eco_text_primary));
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setTypeface(null, android.graphics.Typeface.BOLD);
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setTypeface(null, android.graphics.Typeface.BOLD);
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setTextSize(18);
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setTextSize(18);
        });

        dialog.show();
    }

    private void createFeedbackNotification(String userId, String userRole) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        String otherUserId = "buyer".equals(userRole)
                ? transaction.getSellerId()
                : transaction.getBuyerId();

        Log.d("TransactionChatActivity", "Creating feedback for userId: " + userId +
                ", other user is: " + otherUserId);
        String productTitle = (product != null && product.getTitle() != null)
                ? product.getTitle()
                : "your product";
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

                    createAndSaveNotification(userId, userRole, otherUserId, productTitle, otherUserName);
                })
                .addOnFailureListener(e -> {
                    Log.e("TransactionChatActivity", "Error getting other user details", e);
                    createAndSaveNotification(userId, userRole, otherUserId, productTitle, null);
                });
    }

    private void createAndSaveNotification(String userId, String userRole, String otherUserId,
                                           String productTitle, String otherUserName) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();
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

        feedbackNotification.put("otherUserName", otherUserName);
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
        db.collection("users")
                .document(userId)
                .collection("notifications")
                .add(feedbackNotification)
                .addOnSuccessListener(documentReference -> {
                    Log.d("TransactionChatActivity", "Feedback notification saved successfully");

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

    private void setupOptionsMenu(String status) {
        ImageButton optionsButton = findViewById(R.id.optionsButton);
        if ("pending".equals(status) || "accepted".equals(status)) {
            optionsButton.setVisibility(View.VISIBLE);
            optionsButton.setOnClickListener(v -> showOptionsPopupMenu());
        } else {
            optionsButton.setVisibility(View.GONE);
        }

        Button cancelTransactionButton = findViewById(R.id.cancelTransactionButton);
        if (cancelTransactionButton != null) {
            cancelTransactionButton.setVisibility(View.GONE);
        }
    }

    private void showOptionsPopupMenu() {
        PopupMenu popup = new PopupMenu(this, findViewById(R.id.optionsButton));
        popup.getMenuInflater().inflate(R.menu.transaction_options_menu, popup.getMenu());

        popup.setOnMenuItemClickListener(item -> {
            int itemId = item.getItemId();
            if (itemId == R.id.menu_cancel_transaction) {
                confirmCancelTransaction();
                return true;
            }
            return false;
        });

        popup.show();
    }

    private void confirmCancelTransaction() {
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Cancel Transaction")
                .setMessage("Are you sure you want to cancel this transaction?")
                .setPositiveButton("Yes", (dialogInterface, which) -> cancelTransaction())
                .setNegativeButton("No", null)
                .create();

        dialog.setOnShowListener(dialogInterface -> {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(getResources().getColor(R.color.eco_text_primary));
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setTextColor(getResources().getColor(R.color.eco_text_primary));
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setTypeface(null, android.graphics.Typeface.BOLD);
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setTypeface(null, android.graphics.Typeface.BOLD);
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setTextSize(18);
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setTextSize(18);
        });

        dialog.show();
    }

    private void cancelTransaction() {
        db.collection("transactions")
                .document(transactionId)
                .update("status", "cancelled",
                        "cancelledAt", System.currentTimeMillis())
                .addOnSuccessListener(unused -> {
                    Toast.makeText(this, "Transaction cancelled!", Toast.LENGTH_SHORT).show();
                    completeTransactionButton.setVisibility(View.GONE);
                    findViewById(R.id.optionsButton).setVisibility(View.GONE);

                    db.collection("products")
                            .document(transaction.getProductId())
                            .update("isAvailable", true)
                            .addOnSuccessListener(aVoid -> {
                                Log.d("TransactionChatActivity", "Product marked as available in database");

                                TransactionUtils.updateProductAvailabilityFromTransaction(transactionId, "cancelled");
                            })
                            .addOnFailureListener(e -> {
                                Log.e("TransactionChatActivity", "Failed to update product availability", e);
                            });

                    String otherUserId = currentUserId.equals(transaction.getBuyerId()) ?
                            transaction.getSellerId() : transaction.getBuyerId();

                    if (receiverId == null) {
                        receiverId = otherUserId;
                        Log.d("TransactionChatActivity", "Updated receiverId in cancelTransaction: " + receiverId);
                    }

                    Map<String, Object> notification = new HashMap<>();
                    notification.put("title", "Transaction Cancelled");
                    notification.put("message", "The transaction for " + product.getTitle() + " has been cancelled");
                    notification.put("timestamp", System.currentTimeMillis());
                    notification.put("type", "info");
                    notification.put("fromUserId", currentUserId);
                    notification.put("transactionId", transactionId);

                    db.collection("users")
                            .document(otherUserId)
                            .collection("notifications")
                            .add(notification)
                            .addOnSuccessListener(documentReference -> {
                                Log.d("TransactionChatActivity", "Notification sent to other user");

                                transaction.setStatus("cancelled");
                                updateChatUIForStatus();

                                String systemMessage = "Transaction has been cancelled by " +
                                        (currentUserId.equals(transaction.getBuyerId()) ? "buyer" : "seller");
                                sendSystemMessage(systemMessage);
                                sendCancellationPushNotification(otherUserId, product.getTitle());
                            })
                            .addOnFailureListener(e -> {
                                Log.e("TransactionChatActivity", "Failed to send notification", e);
                            });
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(this, "Error cancelling transaction", Toast.LENGTH_SHORT).show();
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
                        Log.d("TransactionChatActivity", "Notification added for processing"))
                .addOnFailureListener(e ->
                        Log.e("TransactionChatActivity", "Error saving notification", e));
    }

    private void sendSystemMessage(String messageText) {
        String messageId = db.collection("transactions")
                .document(transactionId)
                .collection("messages")
                .document()
                .getId();

        MessageModel message = new MessageModel("system", "all", messageText, System.currentTimeMillis());
        message.setRead(true);

        db.collection("transactions")
                .document(transactionId)
                .collection("messages")
                .document(messageId)
                .set(message)
                .addOnSuccessListener(aVoid -> {
                    Log.d("TransactionChatActivity", "System message sent successfully");
                })
                .addOnFailureListener(e -> {
                    Log.e("TransactionChatActivity", "Error sending system message", e);
                });
    }

    private void sendCancellationPushNotification(String otherUserId, String productTitle) {
        Map<String, Object> notification = new HashMap<>();
        notification.put("title", "Transaction Cancelled");
        notification.put("message", "The transaction for " + productTitle + " has been cancelled");
        notification.put("timestamp", System.currentTimeMillis());
        notification.put("type", "info");
        notification.put("fromUserId", currentUserId);
        notification.put("transactionId", transactionId);

        db.collection("users")
                .document(otherUserId)
                .get()
                .addOnSuccessListener(doc -> {
                    if (doc.exists() && doc.contains("fcmToken")) {
                        String token = doc.getString("fcmToken");

                        Map<String, Object> pushNotification = new HashMap<>();
                        pushNotification.put("token", token);
                        pushNotification.put("title", notification.get("title"));
                        pushNotification.put("message", notification.get("message"));
                        pushNotification.put("type", "info");
                        pushNotification.put("transactionId", notification.get("transactionId"));
                        pushNotification.put("timestamp", System.currentTimeMillis());
                        pushNotification.put("processed", false);

                        db.collection("notifications")
                                .add(pushNotification)
                                .addOnSuccessListener(ref -> {
                                    Log.d("TransactionChatActivity", "Push notification sent to other user");
                                })
                                .addOnFailureListener(e -> {
                                    Log.e("TransactionChatActivity", "Failed to send push notification", e);
                                });
                    }
                });
    }
}
