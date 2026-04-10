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
import java.util.List;
import java.util.Locale;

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

        if (notification == null) {
            holder.titleTextView.setText("Invalid notification");
            holder.titleTextView.setTextColor(ContextCompat.getColor(context, R.color.eco_text_secondary));
            holder.messageTextView.setText("");
            holder.timeTextView.setText("");
            holder.statusTextView.setVisibility(View.GONE);
            holder.iconImageView.setImageResource(R.drawable.ic_info);
            return;
        }

        SimpleDateFormat sdf = new SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault());
        String formattedDate = sdf.format(new Date(notification.getTimestamp()));
        holder.timeTextView.setText(formattedDate);

        holder.statusTextView.setVisibility(View.VISIBLE);
        holder.statusTextView.setTextColor(ContextCompat.getColor(context, R.color.eco_text_primary));

        final String type = notification.getType();
        if (type == null) {
            holder.titleTextView.setText("Unknown notification");
            holder.titleTextView.setTextColor(ContextCompat.getColor(context, R.color.eco_text_primary));
            holder.messageTextView.setText("");
            return;
        }

        if (type.equals("feedback_request")) {
            holder.iconImageView.setImageResource(R.drawable.ic_feedback_face);
            holder.titleTextView.setText("Please leave feedback");
            holder.titleTextView.setTextColor(ContextCompat.getColor(context, R.color.eco_text_primary));
            holder.statusTextView.setText("View");

            String otherUserId = notification.getOtherUserId();
            String productId = notification.getProductId();

            if (otherUserId != null && productId != null) {
                holder.messageTextView.setText("Leave feedback for your transaction");

                FirebaseFirestore db = FirebaseFirestore.getInstance();
                db.collection("users").document(otherUserId).get()
                        .addOnSuccessListener(userDoc -> {
                            String username = userDoc.getString("username");

                            db.collection("products").document(productId).get()
                                    .addOnSuccessListener(productDoc -> {
                                        String productName = productDoc.getString("title");

                                        if (username != null && productName != null) {
                                            holder.messageTextView.setText("Leave feedback for your transaction with " +
                                                    username + " on " + productName);
                                        }
                                    });
                        });
            } else {
                holder.messageTextView.setText("Leave feedback for your transaction");
            }

        } else if (type.equals("request")) {
            holder.iconImageView.setImageResource(R.drawable.ic_gift);
            holder.titleTextView.setText("New request received");
            holder.titleTextView.setTextColor(ContextCompat.getColor(context, R.color.eco_text_primary));
            holder.statusTextView.setText("View");

            String fromUserId = notification.getFromUserId();
            if (fromUserId != null) {
                FirebaseFirestore.getInstance().collection("users").document(fromUserId).get()
                        .addOnSuccessListener(userDoc -> {
                            String username = userDoc.getString("username");
                            if (username != null) {
                                holder.messageTextView.setText(username + " has sent you a request.");
                            } else {
                                holder.messageTextView.setText("Someone has sent you a request.");
                            }
                        })
                        .addOnFailureListener(e -> {
                            holder.messageTextView.setText("Someone has sent you a request.");
                        });
            } else {
                holder.messageTextView.setText("You have received a request.");
            }

        } else if (type.equals("transaction_completed")) {
            holder.iconImageView.setImageResource(R.drawable.ic_notification);
            holder.titleTextView.setText("Transaction completed");
            holder.titleTextView.setTextColor(ContextCompat.getColor(context, R.color.eco_text_primary));
            holder.statusTextView.setText("View");
            holder.messageTextView.setText("Your transaction has been completed");
        } else if (type.equals("expired") || type.equals("expiration")) {
            holder.iconImageView.setImageResource(R.drawable.ic_notification);
            holder.titleTextView.setText("Anunț expirat");
            holder.titleTextView.setTextColor(ContextCompat.getColor(context, R.color.eco_text_primary));
            holder.statusTextView.setText("View");
            holder.messageTextView.setText("Anunțul tău a expirat. Apasă pentru a-l revedea");

            if (notification.getProductId() == null) {
                Log.e("NotificationsAdapter", "ERROR: productId is null for expired notification ID: " + notification.getNotificationId());
            } else {
                Log.d("NotificationsAdapter", "Expired notification has productId: " + notification.getProductId());
            }

            holder.itemView.setOnClickListener(v -> {
                String productId = notification.getProductId();
                if (productId != null) {
                    Log.d("NotificationsAdapter", "Directly handling expired notification click with productId: " + productId);

                    notification.setRead(true);

                    holder.itemView.setBackgroundColor(ContextCompat.getColor(context, android.R.color.transparent));
                    Intent intent = new Intent(context, com.example.aplicatielicenta.product.ProductDetailActivity.class);
                    intent.putExtra("PRODUCT_ID", productId);
                    intent.putExtra("fromNotification", true);
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                    context.startActivity(intent);
                } else {
                    Log.e("NotificationsAdapter", "Cannot navigate - productId is null for expired notification");
                    Toast.makeText(context, "Error: Product ID not found", Toast.LENGTH_LONG).show();
                    if (listener != null) {
                        listener.onNotificationClick(notification);
                    }
                }
            });

        } else {
            holder.iconImageView.setImageResource(R.drawable.ic_notification);
            holder.titleTextView.setText(notification.getTitle() != null ? notification.getTitle() : "Notification");
            holder.titleTextView.setTextColor(ContextCompat.getColor(context, R.color.eco_text_primary));
            holder.statusTextView.setText("View");

            if (notification.getMessage() != null) {
                holder.messageTextView.setText(notification.getMessage());
            } else {
                holder.messageTextView.setText("");
            }
        }

        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                if (Boolean.FALSE.equals(notification.getRead())) {
                    notification.setRead(true);
                    holder.itemView.setBackgroundColor(ContextCompat.getColor(context, android.R.color.transparent));
                }
                Log.d("NotificationsAdapter", "Clicked notification type: " + notification.getType() +
                        ", productId: " + notification.getProductId());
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