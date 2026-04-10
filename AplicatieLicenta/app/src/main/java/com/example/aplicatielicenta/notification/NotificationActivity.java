package com.example.aplicatielicenta.notification;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import android.graphics.Color;
import com.example.aplicatielicenta.transaction.TransactionChatActivity;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.example.aplicatielicenta.R;
import com.example.aplicatielicenta.models.TransactionModel;
import com.example.aplicatielicenta.notification.NotificationModel;
import com.example.aplicatielicenta.product.ProductDetailActivity;
import com.example.aplicatielicenta.transaction.TransactionUtils;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.HashMap;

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
        getWindow().setStatusBarColor(getResources().getColor(R.color.eco_secondary));
        getWindow().setNavigationBarColor(getResources().getColor(R.color.eco_secondary));
        getWindow().getDecorView().setSystemUiVisibility(0);

        notificationsRecyclerView = findViewById(R.id.recycler_notifications);
        ImageView backButton = findViewById(R.id.back_btn);
        backButton.setOnClickListener(v -> finish());

        db = FirebaseFirestore.getInstance();
        currentUserId = FirebaseAuth.getInstance().getCurrentUser().getUid();
        notificationsRecyclerView = findViewById(R.id.recycler_notifications);

        notificationsList = new ArrayList<>();
        adapter = new NotificationsAdapter(this, notificationsList, notification -> {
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
                    showRequestDialog(notification);
                } else {
                    Toast.makeText(this, "You already responded to this request.", Toast.LENGTH_SHORT).show();
                }
                break;

            case "expired":
            case "expiration":
                Toast.makeText(this, "Product has expired", Toast.LENGTH_SHORT).show();
                Log.d("NotificationDebug", "Expired/Expiration notification clicked, productId: " + notification.getProductId());
                if (notification.getProductId() != null) {
                    openProductDetailPage(notification.getProductId());
                } else {
                    Log.e("NotificationDebug", "ERROR: productId is null for expired/expiration notification!");
                    Toast.makeText(this, "Error: Product ID not found", Toast.LENGTH_LONG).show();
                }
                break;

            default:
                if (notification.getTransactionId() != null) {
                    openTransactionChat(notification.getTransactionId());
                }
                break;
        }
    }

    private void showRequestDialog(NotificationModel notification) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this, R.style.AlertDialogTheme);
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_request, null);
        builder.setView(dialogView);
        AlertDialog dialog = builder.create();
        dialog.getWindow().setBackgroundDrawableResource(R.drawable.dialog_background);
        TextView tvProductName = dialogView.findViewById(R.id.tv_product_name);
        TextView tvUserName = dialogView.findViewById(R.id.tv_user_name);
        TextView tvPickupTime = dialogView.findViewById(R.id.tv_pickup_time);
        TextView tvMessage = dialogView.findViewById(R.id.tv_message);

        if (notification.getProductName() != null) {
            tvProductName.setText(notification.getProductName());
        }

        String fromUserId = notification.getFromUserId();
        if (fromUserId != null) {
            db.collection("users").document(fromUserId).get()
                    .addOnSuccessListener(userDoc -> {
                        String username = userDoc.getString("username");
                        if (username != null) {
                            tvUserName.setText("From: " + username);
                            notification.setOtherUserName(username);
                        }
                    })
                    .addOnFailureListener(e -> {
                        if (notification.getOtherUserName() != null) {
                            tvUserName.setText("From: " + notification.getOtherUserName());
                        }
                    });
        } else if (notification.getOtherUserName() != null) {
            tvUserName.setText("From: " + notification.getOtherUserName());
        } else {
            tvUserName.setText("From: Unknown user");
        }
        db.collection("transactions")
                .document(notification.getTransactionId())
                .get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (documentSnapshot.exists()) {
                        TransactionModel transaction = documentSnapshot.toObject(TransactionModel.class);
                        if (transaction != null) {
                            if (transaction.getRequestedPickupTime() != null) {
                                tvPickupTime.setText(transaction.getRequestedPickupTime());
                            } else {
                                tvPickupTime.setText("Not specified");
                            }

                            if (transaction.getInitialMessage() != null) {
                                tvMessage.setText(transaction.getInitialMessage());
                            } else {
                                tvMessage.setText("No message provided");
                            }

                            if (tvProductName.getText().toString().equals("Product Name") &&
                                    transaction.getProductTitle() != null) {
                                tvProductName.setText(transaction.getProductTitle());
                            }

                            Button btnAccept = dialogView.findViewById(R.id.btn_accept);
                            Button btnReject = dialogView.findViewById(R.id.btn_reject);
                            Button btnCancel = dialogView.findViewById(R.id.btn_cancel);

                            btnAccept.setOnClickListener(v -> {
                                acceptRequestAndOpenChat(notification);
                                dialog.dismiss();
                            });

                            btnReject.setOnClickListener(v -> {
                                db.collection("transactions")
                                        .document(notification.getTransactionId())
                                        .update("status", "rejected");

                                db.collection("users")
                                        .document(currentUserId)
                                        .collection("notifications")
                                        .document(notification.getNotificationId())
                                        .update("status", "rejected");

                                Toast.makeText(NotificationActivity.this, "Request rejected", Toast.LENGTH_SHORT).show();
                                dialog.dismiss();
                            });

                            btnCancel.setOnClickListener(v -> dialog.dismiss());

                            dialog.show();
                        }
                    }
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(NotificationActivity.this, "Error loading request details", Toast.LENGTH_SHORT).show();

                    Button btnAccept = dialogView.findViewById(R.id.btn_accept);
                    Button btnReject = dialogView.findViewById(R.id.btn_reject);
                    Button btnCancel = dialogView.findViewById(R.id.btn_cancel);

                    btnAccept.setOnClickListener(v -> {
                        acceptRequestAndOpenChat(notification);
                        dialog.dismiss();
                    });

                    btnReject.setOnClickListener(v -> {
                        db.collection("transactions")
                                .document(notification.getTransactionId())
                                .update("status", "rejected");

                        db.collection("users")
                                .document(currentUserId)
                                .collection("notifications")
                                .document(notification.getNotificationId())
                                .update("status", "rejected");

                        Toast.makeText(NotificationActivity.this, "Request rejected", Toast.LENGTH_SHORT).show();
                        dialog.dismiss();
                    });

                    btnCancel.setOnClickListener(v -> dialog.dismiss());

                    dialog.show();
                });
    }

    private void acceptRequestAndOpenChat(NotificationModel notification) {
        db.collection("transactions")
                .document(notification.getTransactionId())
                .get()
                .addOnSuccessListener(transactionDoc -> {
                    if (transactionDoc.exists()) {
                        TransactionModel transaction = transactionDoc.toObject(TransactionModel.class);
                        if (transaction != null) {
                            String productId = transaction.getProductId();

                            db.collection("transactions")
                                    .whereEqualTo("productId", productId)
                                    .whereEqualTo("status", "accepted")
                                    .get()
                                    .addOnSuccessListener(querySnapshot -> {
                                        if (!querySnapshot.isEmpty()) {
                                            AlertDialog.Builder builder = new AlertDialog.Builder(this, R.style.AlertDialogTheme);
                                            AlertDialog dialog = builder.setTitle("Transaction Already Accepted")
                                                    .setMessage("You have already accepted a transaction for this product. You can cancel the current transaction if you want to accept a different one.")
                                                    .setPositiveButton("OK", (dialogInterface, which) -> {
                                                        dialogInterface.dismiss();
                                                    })
                                                    .create();

                                            dialog.setOnShowListener(dialogInterface -> {
                                                dialog.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(getResources().getColor(R.color.eco_text_primary));
                                                dialog.getButton(AlertDialog.BUTTON_POSITIVE).setTextSize(16);
                                                dialog.getButton(AlertDialog.BUTTON_POSITIVE).setTypeface(null, android.graphics.Typeface.BOLD);
                                            });

                                            dialog.show();
                                        } else {
                                            proceedWithAcceptance(notification);
                                        }
                                    })
                                    .addOnFailureListener(e -> {
                                        Log.e("NotificationActivity", "Error checking existing transactions", e);
                                        Toast.makeText(this, "Error checking existing transactions", Toast.LENGTH_SHORT).show();
                                    });
                        }
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e("NotificationActivity", "Error getting transaction details", e);
                    Toast.makeText(this, "Error getting transaction details", Toast.LENGTH_SHORT).show();
                });
    }

    private void proceedWithAcceptance(NotificationModel notification) {
        db.collection("transactions")
                .document(notification.getTransactionId())
                .update("status", "accepted")
                .addOnSuccessListener(aVoid -> {
                    db.collection("users")
                            .document(currentUserId)
                            .collection("notifications")
                            .document(notification.getNotificationId())
                            .update("requestResponded", true);

                    TransactionUtils.updateProductAvailabilityFromTransaction(notification.getTransactionId(), "accepted");

                    openTransactionChat(notification.getTransactionId());
                })
                .addOnFailureListener(e -> {
                    Log.e("NotificationActivity", "Error accepting transaction", e);
                    Toast.makeText(this, "Error accepting transaction", Toast.LENGTH_SHORT).show();
                });
    }

    private void markNotificationAsRead(String notificationId) {
        Log.d("NotificationDebug", "Would have marked notification as read: " + notificationId);
    }

    private void showFeedbackDialog(NotificationModel notification) {
        FeedbackDialogFragment dialog = FeedbackDialogFragment.newInstance(
                notification.getTransactionId(),
                notification.getProductId(),
                notification.getUserRole(),
                notification.getNotificationId()
        );
        dialog.show(getSupportFragmentManager(), "FeedbackDialog");
    }

    private void openTransactionChat(String transactionId) {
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

    private void openProductDetailPage(String productId) {
        Log.d("NotificationDebug", "Opening product detail page with ID: " + productId);
        Intent intent = new Intent(this, ProductDetailActivity.class);
        intent.putExtra("PRODUCT_ID", productId);
        intent.putExtra("fromNotification", true);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        startActivity(intent);
        Log.d("NotificationDebug", "Intent started for product detail");
    }
}