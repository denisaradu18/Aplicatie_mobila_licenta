package com.example.aplicatielicenta.transaction;

import android.content.Context;
import android.content.Intent;
import android.util.Log;

import com.example.aplicatielicenta.models.TransactionWithDetails;
import com.google.firebase.firestore.FirebaseFirestore;

public class TransactionUtils {

    public static Intent openChatIntent(Context context, TransactionWithDetails transaction) {
        Intent intent = new Intent(context, TransactionChatActivity.class);

        String transactionId = transaction.getTransaction().getTransactionId();
        String otherUserId = transaction.getTransaction().getOtherUserId();

        intent.putExtra("transactionId", transactionId);
        intent.putExtra("receiverId", otherUserId);

        return intent;
    }
    public static void updateProductAvailabilityFromTransaction(String transactionId, String newStatus) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();

        db.collection("transactions")
                .document(transactionId)
                .get()
                .addOnSuccessListener(transactionDoc -> {
                    if (transactionDoc.exists()) {
                        String productId = transactionDoc.getString("productId");
                        if (productId != null && !productId.isEmpty()) {
                            boolean shouldBeAvailable = "cancelled".equals(newStatus) || "rejected".equals(newStatus);

                            db.collection("products")
                                    .document(productId)
                                    .update("isAvailable", shouldBeAvailable)
                                    .addOnSuccessListener(unused ->
                                            Log.d("TransactionUtils", "✅ Product marked as " +
                                                    (shouldBeAvailable ? "available" : "unavailable") +
                                                    " for transaction: " + transactionId))
                                    .addOnFailureListener(e ->
                                            Log.e("TransactionUtils", "Failed to update product availability", e));
                        }
                    }
                })
                .addOnFailureListener(e ->
                        Log.e("TransactionUtils", "Failed to fetch transaction for updating availability", e));
    }
}
