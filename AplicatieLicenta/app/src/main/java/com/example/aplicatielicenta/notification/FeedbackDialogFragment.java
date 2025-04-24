package com.example.aplicatielicenta.notification;

import android.app.AlertDialog;
import android.app.Dialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.RatingBar;
import android.widget.Toast;

import androidx.fragment.app.DialogFragment;

import com.example.aplicatielicenta.R;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;

public class FeedbackDialogFragment extends DialogFragment {
    private String transactionId;
    private String productId;
    private String userRole;
    private String notificationId;
    private RatingBar ratingBar;
    private EditText commentEditText;

    public static FeedbackDialogFragment newInstance(String transactionId, String productId,
                                                     String userRole, String notificationId) {
        FeedbackDialogFragment fragment = new FeedbackDialogFragment();
        Bundle args = new Bundle();
        args.putString("transactionId", transactionId);
        args.putString("productId", productId);
        args.putString("userRole", userRole);
        args.putString("notificationId", notificationId);
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            transactionId = getArguments().getString("transactionId");
            productId = getArguments().getString("productId");
            userRole = getArguments().getString("userRole");
            notificationId = getArguments().getString("notificationId");
        }
    }

    @Override
    public Dialog onCreateDialog(Bundle savedInstanceState) {
        AlertDialog.Builder builder = new AlertDialog.Builder(getActivity());

        // Inflează layout-ul pentru dialog
        LayoutInflater inflater = requireActivity().getLayoutInflater();
        View view = inflater.inflate(R.layout.dialog_feedback, null);

        ratingBar = view.findViewById(R.id.ratingBar);
        commentEditText = view.findViewById(R.id.commentEditText);

        // Construiește dialogul
        builder.setView(view)
                .setTitle("Leave Feedback")
                .setPositiveButton("Submit", (dialog, which) -> {
                    submitFeedback();
                })
                .setNegativeButton("Cancel", (dialog, which) -> {
                    dialog.dismiss();
                });

        return builder.create();
    }

    private void submitFeedback() {
        float rating = ratingBar.getRating();
        String comment = commentEditText.getText().toString().trim();

        if (rating == 0) {
            Toast.makeText(getContext(), "Please provide a rating", Toast.LENGTH_SHORT).show();
            return;
        }

        FirebaseFirestore db = FirebaseFirestore.getInstance();
        String currentUserId = FirebaseAuth.getInstance().getCurrentUser().getUid();

        // Crează obiectul de feedback
        Map<String, Object> feedbackData = new HashMap<>();
        feedbackData.put("userId", currentUserId);
        feedbackData.put("transactionId", transactionId);
        feedbackData.put("productId", productId);
        feedbackData.put("rating", rating);
        feedbackData.put("comment", comment);
        feedbackData.put("timestamp", System.currentTimeMillis());
        feedbackData.put("userRole", userRole);

        // Salvează feedback-ul în Firestore
        db.collection("feedback")
                .add(feedbackData)
                .addOnSuccessListener(documentReference -> {
                    // Marchează notificarea ca având feedback oferit
                    db.collection("users")
                            .document(currentUserId)
                            .collection("notifications")
                            .document(notificationId)
                            .update("feedbackProvided", true)
                            .addOnSuccessListener(aVoid -> {
                                Toast.makeText(getContext(), "Thank you for your feedback!", Toast.LENGTH_SHORT).show();

                                // Actualizează și ratingul utilizatorului sau produsului
                                updateRating(userRole);
                            });
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(getContext(), "Error submitting feedback", Toast.LENGTH_SHORT).show();
                });
    }

    private void updateRating(String userRole) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();

        // Obține toate feedback-urile pentru a calcula ratingul mediu
        if ("buyer".equals(userRole)) {
            // Dacă utilizatorul curent este cumpărătorul, actualizează rating-ul vânzătorului
            db.collection("transactions")
                    .document(transactionId)
                    .get()
                    .addOnSuccessListener(transactionDoc -> {
                        if (transactionDoc.exists()) {
                            String sellerId = transactionDoc.getString("sellerId");
                            if (sellerId != null) {
                                updateUserRating(sellerId);
                            }
                        }
                    });
        } else {
            // Dacă utilizatorul curent este vânzătorul, actualizează rating-ul cumpărătorului
            db.collection("transactions")
                    .document(transactionId)
                    .get()
                    .addOnSuccessListener(transactionDoc -> {
                        if (transactionDoc.exists()) {
                            String buyerId = transactionDoc.getString("buyerId");
                            if (buyerId != null) {
                                updateUserRating(buyerId);
                            }
                        }
                    });
        }

        // Actualizează și rating-ul produsului
        updateProductRating(productId);
    }

    private void updateUserRating(String userId) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();

        db.collection("feedback")
                .whereEqualTo("userId", userId)
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    float totalRating = 0;
                    int count = 0;

                    for (DocumentSnapshot doc : queryDocumentSnapshots) {
                        if (doc.contains("rating")) {
                            totalRating += doc.getDouble("rating").floatValue();
                            count++;
                        }
                    }

                    if (count > 0) {
                        float averageRating = totalRating / count;

                        // Actualizează rating-ul utilizatorului
                        db.collection("users")
                                .document(userId)
                                .update("rating", averageRating);
                    }
                });
    }

    private void updateProductRating(String productId) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();

        db.collection("feedback")
                .whereEqualTo("productId", productId)
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    float totalRating = 0;
                    int count = 0;

                    for (DocumentSnapshot doc : queryDocumentSnapshots) {
                        if (doc.contains("rating")) {
                            totalRating += doc.getDouble("rating").floatValue();
                            count++;
                        }
                    }

                    if (count > 0) {
                        float averageRating = totalRating / count;

                        // Actualizează rating-ul produsului
                        db.collection("products")
                                .document(productId)
                                .update("rating", averageRating);
                    }
                });
    }
}
