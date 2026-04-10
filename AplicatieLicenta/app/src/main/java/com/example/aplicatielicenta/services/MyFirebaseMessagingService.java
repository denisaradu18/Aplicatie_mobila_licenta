package com.example.aplicatielicenta.services;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.os.Build;
import android.util.Log;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import com.example.aplicatielicenta.R;
import com.example.aplicatielicenta.models.Product;
import com.example.aplicatielicenta.product.ProductDetailActivity;
import com.example.aplicatielicenta.main.MainActivity;
import com.example.aplicatielicenta.transaction.TransactionChatActivity;
import com.example.aplicatielicenta.transaction.TransactionsActivity;
import com.example.aplicatielicenta.notification.NotificationActivity;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.Timer;
import java.util.TimerTask;
import java.util.Map;

import android.media.RingtoneManager;
import android.net.Uri;

public class MyFirebaseMessagingService extends FirebaseMessagingService {
    private static final String TAG = "FCMService";
    private static final String CHANNEL_ID = "favorite_expiration_channel";
    private static final String TRANSACTIONS_CHANNEL_ID = "transactions_channel";
    private static final String MESSAGES_CHANNEL_ID = "messages_channel";
    private static final String GENERAL_CHANNEL_ID = "general_channel";
    private static final int NOTIFICATION_ID = 1001;
    private static final long ONE_DAY_MILLIS = 24 * 60 * 60 * 1000;
    private static final long CHECK_INTERVAL = 6 * 60 * 60 * 1000;
    private static Timer timer;

    @Override
    public void onMessageReceived(RemoteMessage remoteMessage) {
        super.onMessageReceived(remoteMessage);
        createNotificationChannels();

        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser == null) {
            Log.d(TAG, "No user logged in, not showing notification");
            return;
        }
        String currentUserId = currentUser.getUid();

        if (remoteMessage.getData().size() > 0) {
            Map<String, String> data = remoteMessage.getData();
            String notificationType = data.get("type");
            String toUserId = data.get("toUserId");

            if (toUserId != null && !toUserId.equals(currentUserId)) {
                Log.d(TAG, "Notification intended for user " + toUserId + ", not for current user " + currentUserId);
                return;
            }

            Log.d(TAG, "Notification type: " + notificationType);
            if (notificationType != null) {
                switch (notificationType) {
                    case "chat_message":
                        handleChatMessageNotification(data);
                        break;
                    case "transaction_status":
                        handleTransactionStatusNotification(data);
                        break;
                    case "product_expiration":
                        handleProductExpirationNotification(data);
                        break;
                    case "product_added":
                        handleProductAddedNotification(data);
                        break;
                    default:
                        handleDefaultNotification(data);
                        break;
                }
            } else {
                handleDefaultNotification(data);
            }
        }

        if (remoteMessage.getNotification() != null) {
            Log.d("FCM", "Notificare primită: " + remoteMessage.getNotification().getBody());

            String title = remoteMessage.getNotification().getTitle();
            String body = remoteMessage.getNotification().getBody();

            Intent intent = new Intent(this, MainActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
            showNotification(GENERAL_CHANNEL_ID, title, body, intent, (int) (System.currentTimeMillis() % Integer.MAX_VALUE));
        }
    }

    private void handleChatMessageNotification(Map<String, String> data) {
        String title = data.get("title") != null ? data.get("title") : "New message";
        String body = data.get("body") != null ? data.get("body") : "You have received a new message";
        String transactionId = data.get("transactionId");
        String senderId = data.get("senderId");

        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser == null) return;
        String currentUserId = currentUser.getUid();

        if (senderId != null && senderId.equals(currentUserId)) {
            Log.d(TAG, "Ignoring chat notification for message sent by current user");
            return;
        }
        Intent intent = new Intent(this, TransactionChatActivity.class);
        if (transactionId != null) {
            intent.putExtra("TRANSACTION_ID", transactionId);
        }
        if (senderId != null) {
            intent.putExtra("SENDER_ID", senderId);
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);

        int notificationId = (transactionId != null) ?
                transactionId.hashCode() :
                (senderId != null ? senderId.hashCode() : (int) (System.currentTimeMillis() % Integer.MAX_VALUE));

        showNotification(MESSAGES_CHANNEL_ID, title, body, intent, notificationId);
    }

    private void handleTransactionStatusNotification(Map<String, String> data) {
        String title = data.get("title") != null ? data.get("title") : "Transaction update";
        String body = data.get("body") != null ? data.get("body") : "Your transaction status has been updated";
        String transactionId = data.get("transactionId");
        String status = data.get("status");
        Intent intent;
        if (transactionId != null) {
            intent = new Intent(this, TransactionChatActivity.class);
            intent.putExtra("TRANSACTION_ID", transactionId);
            if (status != null) {
                intent.putExtra("STATUS", status);
            }
        } else {
            intent = new Intent(this, TransactionsActivity.class);
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);

        int notificationId = (transactionId != null) ?
                transactionId.hashCode() : 2000 + (int) (System.currentTimeMillis() % 1000);

        showNotification(TRANSACTIONS_CHANNEL_ID, title, body, intent, notificationId);
    }

    private void handleProductExpirationNotification(Map<String, String> data) {
        String title = data.get("title") != null ? data.get("title") : "Product expires soon";
        String body = data.get("body") != null ? data.get("body") : "A favorite product will expire soon";
        String productId = data.get("productId");

        Intent intent = new Intent(this, ProductDetailActivity.class);
        if (productId != null) {
            intent.putExtra("PRODUCT_ID", productId);
        }
        intent.putExtra("fromNotification", true);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);

        int notificationId = (productId != null) ?
                productId.hashCode() : 3000 + (int) (System.currentTimeMillis() % 1000);

        showNotification(CHANNEL_ID, title, body, intent, notificationId);
    }

    private void handleProductAddedNotification(Map<String, String> data) {
        String title = data.get("title") != null ? data.get("title") : "New product added";
        String body = data.get("body") != null ? data.get("body") : "A new product has been added near you";
        String productId = data.get("productId");

        Intent intent;
        if (productId != null) {
            intent = new Intent(this, ProductDetailActivity.class);
            intent.putExtra("PRODUCT_ID", productId);
        } else {
            intent = new Intent(this, MainActivity.class);
            intent.putExtra("openTab", "home");
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);

        int notificationId = (productId != null) ?
                productId.hashCode() : 4000 + (int) (System.currentTimeMillis() % 1000);

        showNotification(GENERAL_CHANNEL_ID, title, body, intent, notificationId);
    }

    private void handleDefaultNotification(Map<String, String> data) {
        String title = data.get("title") != null ? data.get("title") : "New notification";
        String body = data.get("body") != null ? data.get("body") : "You have a new notification";

        Intent intent = new Intent(this, NotificationActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);

        showNotification(GENERAL_CHANNEL_ID, title, body, intent, (int) (System.currentTimeMillis() % Integer.MAX_VALUE));
    }

    private void showNotification(String channelId, String title, String body, Intent intent, int notificationId) {
        PendingIntent pendingIntent = PendingIntent.getActivity(
                this, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Uri defaultSoundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
        NotificationCompat.Builder builder = new NotificationCompat.Builder(this, channelId)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(title)
                .setContentText(body)
                .setAutoCancel(true)
                .setSound(defaultSoundUri)
                .setContentIntent(pendingIntent);

        if (body != null && body.length() > 40) {
            builder.setStyle(new NotificationCompat.BigTextStyle().bigText(body));
        }
        if (MESSAGES_CHANNEL_ID.equals(channelId) || TRANSACTIONS_CHANNEL_ID.equals(channelId)) {
            builder.setPriority(NotificationCompat.PRIORITY_HIGH);
            builder.setCategory(NotificationCompat.CATEGORY_MESSAGE);
        } else {
            builder.setPriority(NotificationCompat.PRIORITY_DEFAULT);
        }
        try {
            NotificationManagerCompat notificationManager = NotificationManagerCompat.from(this);
            notificationManager.notify(notificationId, builder.build());
            Log.d(TAG, "Notification sent with ID: " + notificationId);
        } catch (SecurityException e) {
            Log.e(TAG, "Permission denied for notification", e);
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        createNotificationChannels();
        startPeriodicFavoriteCheck();
    }
    private void createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager notificationManager = getSystemService(NotificationManager.class);
            if (notificationManager == null) return;

            NotificationChannel expirationChannel = new NotificationChannel(
                    CHANNEL_ID,
                    "Favorite Products Expiration",
                    NotificationManager.IMPORTANCE_HIGH);
            expirationChannel.setDescription("Notifications for favorite products that are about to expire");
            notificationManager.createNotificationChannel(expirationChannel);

            NotificationChannel transactionChannel = new NotificationChannel(
                    TRANSACTIONS_CHANNEL_ID,
                    "Transactions",
                    NotificationManager.IMPORTANCE_HIGH);
            transactionChannel.setDescription("Notifications for transaction updates");
            notificationManager.createNotificationChannel(transactionChannel);

            NotificationChannel messageChannel = new NotificationChannel(
                    MESSAGES_CHANNEL_ID,
                    "Messages",
                    NotificationManager.IMPORTANCE_HIGH);
            messageChannel.setDescription("Notifications for new messages");
            messageChannel.setShowBadge(true);
            notificationManager.createNotificationChannel(messageChannel);
            NotificationChannel generalChannel = new NotificationChannel(
                    GENERAL_CHANNEL_ID,
                    "General",
                    NotificationManager.IMPORTANCE_DEFAULT);
            generalChannel.setDescription("General application notifications");
            notificationManager.createNotificationChannel(generalChannel);
        }
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            CharSequence name = "Favorite Expiration";
            String description = "Notifications for favorite products about to expire";
            int importance = NotificationManager.IMPORTANCE_HIGH;
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, name, importance);
            channel.setDescription(description);

            NotificationManager notificationManager =
                    getSystemService(NotificationManager.class);
            if (notificationManager != null) {
                notificationManager.createNotificationChannel(channel);
            }
        }
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (timer != null) {
            timer.cancel();
            timer = null;
        }
    }

    @Override
    public void onNewToken(String token) {
        super.onNewToken(token);
        Log.d(TAG, "Refreshed token: " + token);

        updateTokenToFirestore(token);
    }

    private void updateTokenToFirestore(String token) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user != null) {
            FirebaseFirestore db = FirebaseFirestore.getInstance();
            Map<String, Object> tokenMap = new HashMap<>();
            tokenMap.put("fcmToken", token);

            db.collection("users").document(user.getUid())
                    .update(tokenMap)
                    .addOnSuccessListener(aVoid -> Log.d(TAG, "FCM Token updated successfully"))
                    .addOnFailureListener(e -> Log.e(TAG, "Failed to update FCM Token", e));
        }
    }

    private void startPeriodicFavoriteCheck() {
        if (timer != null) {
            timer.cancel();
        }

        timer = new Timer();
        timer.schedule(new TimerTask() {
            @Override
            public void run() {
                checkFavoritesExpiringSoon();
            }
        }, 0, CHECK_INTERVAL);

    }

    private void checkFavoritesExpiringSoon() {
        Log.d(TAG, "Checking favorites expiring soon");

        createNotificationChannel();
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser == null) {
            return;
        }

        String currentUserId = currentUser.getUid();
        FirebaseFirestore db = FirebaseFirestore.getInstance();

        db.collection("favorites")
                .whereEqualTo("userId", currentUserId)
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    if (queryDocumentSnapshots.isEmpty()) {
                        return;
                    }

                    Set<String> productIds = new HashSet<>();

                    for (QueryDocumentSnapshot doc : queryDocumentSnapshots) {
                        String productId = doc.getString("productId");
                        if (productId != null) {
                            productIds.add(productId);
                        }
                    }

                    for (String productId : productIds) {
                        checkProductExpiration(db, productId);
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error checking favorites", e);
                });
    }


    private void checkProductExpiration(FirebaseFirestore db, String productId) {
        db.collection("products").document(productId)
                .get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (!documentSnapshot.exists()) {
                        return;
                    }

                    Product product = documentSnapshot.toObject(Product.class);
                    if (product == null) {
                        return;
                    }
                    product.setId(productId);
                    if (isAboutToExpire(product)) {
                        Log.d(TAG, "Product about to expire: " + product.getTitle());
                        sendExpirationNotification(product);
                    }
                });
    }

    private boolean isAboutToExpire(Product product) {
        String expirationDateStr = product.getExpirationDate();
        if (expirationDateStr == null || expirationDateStr.isEmpty()) {
            return false;
        }

        try {
            SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
            Date expirationDate = sdf.parse(expirationDateStr);
            if (expirationDate == null) {
                return false;
            }

            Date now = new Date();
            long timeUntilExpiration = expirationDate.getTime() - now.getTime();
            return timeUntilExpiration > 0 && timeUntilExpiration <= ONE_DAY_MILLIS;
        } catch (ParseException e) {
            Log.e(TAG, "Error parsing expiration date", e);
            return false;
        }
    }

    private void sendExpirationNotification(Product product) {
        Intent intent = new Intent(this, ProductDetailActivity.class);
        intent.putExtra("PRODUCT_ID", product.getId());
        intent.putExtra("fromNotification", true);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);

        PendingIntent pendingIntent = PendingIntent.getActivity(
                this, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Uri defaultSoundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
        NotificationCompat.Builder builder = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle("Favorite product expiring soon!")
                .setContentText("\"" + product.getTitle() + "\" expires within a day. Hurry to save it!")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(pendingIntent)
                .setSound(defaultSoundUri)
                .setAutoCancel(true);

        try {
            NotificationManagerCompat notificationManager = NotificationManagerCompat.from(this);
            notificationManager.notify(NOTIFICATION_ID + product.getId().hashCode(), builder.build());
            Log.d(TAG, "Notification sent for product: " + product.getTitle());
        } catch (SecurityException e) {
            Log.e(TAG, "Permission denied for notification", e);
        }
    }

}
