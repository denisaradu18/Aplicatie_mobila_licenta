package com.example.aplicatielicenta.notification;

import android.content.Context;
import android.content.Intent;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.example.aplicatielicenta.R;
import com.example.aplicatielicenta.notification.NotificationModel;
import com.example.aplicatielicenta.transaction.TransactionChatActivity;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class NotificationsAdapter extends RecyclerView.Adapter<NotificationsAdapter.NotificationViewHolder> {
    private Context context;
    private List<NotificationModel> notificationList;
    private OnNotificationClickListener listener;

    public interface OnNotificationClickListener {
        void onNotificationClick(NotificationModel notification);
    }

    public NotificationsAdapter(Context context, List<NotificationModel> notificationList, OnNotificationClickListener listener) {
        this.context = context;
        this.notificationList = notificationList;
        this.listener = listener;
    }

    @NonNull
    @Override
    public NotificationViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_notification, parent, false);
        return new NotificationViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull NotificationViewHolder holder, int position) {
        NotificationModel notification = notificationList.get(position);

        // Verificăm dacă notification nu este null
        if (notification == null) {
            holder.titleTextView.setText("Invalid notification");
            holder.messageTextView.setText("This notification could not be loaded");
            holder.timeTextView.setText("");
            holder.statusTextView.setVisibility(View.GONE);
            holder.iconImageView.setImageResource(R.drawable.ic_info);
            holder.itemView.setBackgroundColor(ContextCompat.getColor(context, R.color.white));
            return;
        }

        // Setăm titlul dacă există
        if (notification.getTitle() != null) {
            holder.titleTextView.setText(notification.getTitle());
        } else {
            holder.titleTextView.setText("Notification");
        }

        final FirebaseFirestore db = FirebaseFirestore.getInstance();
        final String currentUserId = FirebaseAuth.getInstance().getCurrentUser().getUid();

        // Format date
        SimpleDateFormat sdf = new SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault());
        String formattedDate = sdf.format(new Date(notification.getTimestamp()));
        holder.timeTextView.setText(formattedDate);

        // Style for unread
        holder.itemView.setBackgroundColor(
                Boolean.FALSE.equals(notification.getRead()) ?
                        ContextCompat.getColor(context, R.color.unread_notification) :
                        ContextCompat.getColor(context, R.color.white)
        );

        // Setări implicite pentru toate notificările
        holder.iconImageView.setImageResource(R.drawable.ic_info);
        holder.statusTextView.setVisibility(View.GONE);
        holder.messageTextView.setText("Loading notification...");

        // Verificăm tipul notificării
        final String type = notification.getType();
        if (type == null) {
            holder.messageTextView.setText("Unknown notification type.");
            return;
        }

        // Procesăm notificarea în funcție de tip
        if (type.equals("feedback_request")) {
            holder.iconImageView.setImageResource(R.drawable.ic_feedback);
            holder.messageTextView.setText("Loading feedback info...");

            if (Boolean.TRUE.equals(notification.getFeedbackProvided())) {
                holder.statusTextView.setVisibility(View.VISIBLE);
                holder.statusTextView.setText("Feedback provided");
                holder.statusTextView.setTextColor(ContextCompat.getColor(context, R.color.green));
            } else {
                holder.statusTextView.setVisibility(View.VISIBLE);
                holder.statusTextView.setText("Tap to leave feedback");
                holder.statusTextView.setTextColor(ContextCompat.getColor(context, R.color.colorAccent));
            }

            final String productId = notification.getProductId();
            final String transactionId = notification.getTransactionId();

            if (productId != null && transactionId != null) {
                db.collection("products").document(productId).get().addOnSuccessListener(productDoc -> {
                    final String productName = productDoc.getString("title");

                    db.collection("transactions").document(transactionId).get().addOnSuccessListener(transactionDoc -> {
                        final String userRole = notification.getUserRole();
                        final String otherUserId;

                        if (userRole != null && userRole.equals("buyer")) {
                            otherUserId = transactionDoc.getString("sellerId");
                        } else {
                            otherUserId = transactionDoc.getString("buyerId");
                        }

                        if (otherUserId != null) {
                            db.collection("users").document(otherUserId).get().addOnSuccessListener(userDoc -> {
                                final String otherUserName = userDoc.getString("username");
                                if (productName != null && otherUserName != null) {
                                    String message = "Leave feedback for your transaction with " + otherUserName +
                                            " on \"" + productName + "\"";
                                    holder.messageTextView.setText(message);
                                } else {
                                    holder.messageTextView.setText("Leave feedback for your transaction");
                                }
                            }).addOnFailureListener(e -> {
                                holder.messageTextView.setText("Leave feedback for your transaction");
                            });
                        } else {
                            holder.messageTextView.setText("Leave feedback for your transaction");
                        }
                    }).addOnFailureListener(e -> {
                        holder.messageTextView.setText("Leave feedback for your transaction");
                    });
                }).addOnFailureListener(e -> {
                    holder.messageTextView.setText("Leave feedback for your transaction");
                });
            } else {
                holder.messageTextView.setText("Leave feedback for your transaction");
            }
        } else if (type.equals("request")) {
            holder.iconImageView.setImageResource(R.drawable.ic_request);
            holder.statusTextView.setVisibility(View.VISIBLE);
            holder.messageTextView.setText("Loading request details...");

            final String status = notification.getStatus();
            if (status != null) {
                if (status.equals("accepted")) {
                    holder.statusTextView.setText("Request accepted - Tap to open chat");
                    holder.statusTextView.setTextColor(ContextCompat.getColor(context, R.color.green));
                } else if (status.equals("rejected")) {
                    holder.statusTextView.setText("Request rejected");
                    holder.statusTextView.setTextColor(ContextCompat.getColor(context, R.color.red));
                } else {
                    holder.statusTextView.setText("Tap to respond to request");
                    holder.statusTextView.setTextColor(ContextCompat.getColor(context, R.color.colorAccent));
                }
            } else {
                holder.statusTextView.setText("Tap to view request");
                holder.statusTextView.setTextColor(ContextCompat.getColor(context, R.color.colorAccent));
            }

            final String fromUserId = notification.getFromUserId();
            final String productId = notification.getProductId();
            final String transactionId = notification.getTransactionId();
            final String message = notification.getMessage();

            if (fromUserId != null) {
                db.collection("users").document(fromUserId).get().addOnSuccessListener(userDoc -> {
                    final String fromName = userDoc.getString("username");

                    if (fromName != null && productId != null) {
                        db.collection("products").document(productId).get().addOnSuccessListener(productDoc -> {
                            String prodTitle = productDoc.getString("title");
                            if (prodTitle == null) prodTitle = "a product";
                            final String finalProdTitle = prodTitle;

                            if (transactionId != null) {
                                db.collection("transactions").document(transactionId).get()
                                        .addOnSuccessListener(transactionDoc -> {
                                            String pickupTime = transactionDoc.getString("pickupTime");
                                            String msg = fromName + " has requested your product \"" + finalProdTitle + "\".\n";

                                            if (message != null) {
                                                msg += message;
                                            }

                                            if (pickupTime != null && !pickupTime.isEmpty()) {
                                                msg += "\nPickup time: " + pickupTime;
                                            }
                                            holder.messageTextView.setText(msg);
                                        }).addOnFailureListener(e -> {
                                            String msg = fromName + " has requested your product \"" + finalProdTitle + "\".";
                                            holder.messageTextView.setText(msg);
                                        });
                            } else {
                                String msg = fromName + " has requested your product \"" + finalProdTitle + "\".";
                                if (message != null) {
                                    msg += "\n" + message;
                                }
                                holder.messageTextView.setText(msg);
                            }
                        }).addOnFailureListener(e -> {
                            holder.messageTextView.setText(fromName + " has sent you a request.");
                        });
                    } else {
                        holder.messageTextView.setText(fromName + " has sent you a request.");
                    }
                }).addOnFailureListener(e -> {
                    holder.messageTextView.setText("Someone sent you a request.");
                });
            } else {
                holder.messageTextView.setText("You have received a request.");
            }

        }else if (type.equals("transaction_completed")) {
            holder.iconImageView.setImageResource(R.drawable.ic_notification);
            holder.statusTextView.setVisibility(View.VISIBLE);
            holder.statusTextView.setText("Transaction completed");
            holder.statusTextView.setTextColor(ContextCompat.getColor(context, R.color.green));
            holder.messageTextView.setText("Loading transaction details...");

            final String tId = notification.getTransactionId();

            if (tId != null) {
                db.collection("transactions").document(tId).get().addOnSuccessListener(transactionDoc -> {
                    final String productId = transactionDoc.getString("productId");
                    final String sellerId = transactionDoc.getString("sellerId");

                    // ✅ folosim array ca workaround pentru lambda
                    final String[] sellerName = {null};
                    final String[] productTitle = {null};

                    if (productId != null && sellerId != null) {
                        db.collection("products").document(productId).get().addOnSuccessListener(productDoc -> {
                            productTitle[0] = productDoc.getString("title");

                            db.collection("users").document(sellerId).get().addOnSuccessListener(userDoc -> {
                                sellerName[0] = userDoc.getString("username");

                                StringBuilder messageBuilder = new StringBuilder();

                                if (sellerName[0] != null) {
                                    messageBuilder.append(sellerName[0]);
                                } else {
                                    messageBuilder.append("The seller");
                                }

                                messageBuilder.append(" has marked your transaction");

                                if (productTitle[0] != null) {
                                    messageBuilder.append(" for \"").append(productTitle[0]).append("\"");
                                }

                                messageBuilder.append(" as completed.");

                                holder.messageTextView.setText(messageBuilder.toString());

                            }).addOnFailureListener(e -> {
                                holder.messageTextView.setText("Transaction completed.");
                            });

                        }).addOnFailureListener(e -> {
                            holder.messageTextView.setText("Transaction completed.");
                        });
                    } else {
                        holder.messageTextView.setText("Transaction completed.");
                    }

                }).addOnFailureListener(e -> {
                    holder.messageTextView.setText("Transaction completed.");
                });
            } else {
                holder.messageTextView.setText("Transaction completed.");
            }
        }


        else {
            // Orice alt tip de notificare
            final String message = notification.getMessage();
            if (message != null) {
                holder.messageTextView.setText(message);
            } else {
                holder.messageTextView.setText("No details available");
            }
        }

        // Handle click
        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                // Marcăm notificarea ca citită când utilizatorul face click pe ea
                if (Boolean.FALSE.equals(notification.getRead())) {
                    Map<String, Object> updates = new HashMap<>();
                    updates.put("read", true);

                    // Actualizăm în Firestore
                    final String notificationId = notification.getNotificationId();
                    if (notificationId != null) {
                        db.collection("users").document(currentUserId)
                                .collection("notifications").document(notificationId)
                                .update(updates);

                        // Actualizăm și local
                        notification.setRead(true);
                        holder.itemView.setBackgroundColor(ContextCompat.getColor(context, R.color.white));
                    }
                }

                listener.onNotificationClick(notification);
            }
        });
    }
    @Override
    public int getItemCount() {
        return notificationList.size();
    }


    public static class NotificationViewHolder extends RecyclerView.ViewHolder {
        ImageView iconImageView;
        TextView titleTextView, messageTextView, timeTextView, statusTextView;

        public NotificationViewHolder(@NonNull View itemView) {
            super(itemView);
            iconImageView = itemView.findViewById(R.id.notificationIconImageView);
            titleTextView = itemView.findViewById(R.id.notificationTitleTextView);
            messageTextView = itemView.findViewById(R.id.notificationMessageTextView);
            timeTextView = itemView.findViewById(R.id.notificationTimeTextView);
            statusTextView = itemView.findViewById(R.id.notificationStatusTextView);
        }
    }
}