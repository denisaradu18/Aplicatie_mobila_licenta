package com.example.aplicatielicenta.notification;

import android.app.AlertDialog;
import android.app.Dialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.RatingBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.fragment.app.DialogFragment;

import com.example.aplicatielicenta.R;
import com.example.aplicatielicenta.models.BadgeManager;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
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
        AlertDialog.Builder builder = new AlertDialog.Builder(getActivity(), R.style.AlertDialogTheme);
        LayoutInflater inflater = requireActivity().getLayoutInflater();
        View view = inflater.inflate(R.layout.dialog_feedback, null);
        ratingBar = view.findViewById(R.id.ratingBar);
        commentEditText = view.findViewById(R.id.commentEditText);
        builder.setView(view)
                .setTitle("Leave Feedback")
                .setPositiveButton("Submit", (dialog, which) -> {
                    submitFeedback();
                })
                .setNegativeButton("Cancel", (dialog, which) -> {
                    dialog.dismiss();
                });

        AlertDialog dialog = builder.create();

        dialog.setOnShowListener(dialogInterface -> {
            int titleId = getResources().getIdentifier("alertTitle", "id", "android");
            TextView titleView = dialog.findViewById(titleId);
            if (titleView != null) {
                titleView.setTextColor(getResources().getColor(R.color.eco_text_primary));
            }

            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setBackgroundResource(R.drawable.button_positive_background);
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setBackgroundResource(R.drawable.button_negative_background);
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(getResources().getColor(R.color.white));
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setTextColor(getResources().getColor(R.color.white));
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setPadding(40, 20, 40, 20);
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setPadding(40, 20, 40, 20);
        });

        if (dialog.getWindow() != null) {
            dialog.getWindow().setLayout(
                    (int) (getResources().getDisplayMetrics().widthPixels * 0.9),
                    android.view.WindowManager.LayoutParams.WRAP_CONTENT
            );
        }

        return dialog;
    }

    private void submitFeedback() {
        final float rating = ratingBar.getRating();
        String comment = commentEditText.getText().toString().trim();

        if (rating == 0) {
            Toast.makeText(getContext(), "Please provide a rating", Toast.LENGTH_SHORT).show();
            return;
        }

        FirebaseFirestore db = FirebaseFirestore.getInstance();
        String currentUserId = FirebaseAuth.getInstance().getCurrentUser().getUid();

        db.collection("transactions").document(transactionId).get().addOnSuccessListener(transactionDoc -> {
            if (transactionDoc.exists()) {
               final String receiverUserId;

                if ("buyer".equals(userRole)) {
                    receiverUserId = transactionDoc.getString("sellerId");
                } else {
                    receiverUserId = transactionDoc.getString("buyerId");
                }
                Map<String, Object> feedbackData = new HashMap<>();
                feedbackData.put("userId", currentUserId);
                feedbackData.put("receiverUserId", receiverUserId); // ✅ NOU!
                feedbackData.put("transactionId", transactionId);
                feedbackData.put("productId", productId);
                feedbackData.put("rating", rating);
                feedbackData.put("comment", comment);
                feedbackData.put("timestamp", System.currentTimeMillis());
                feedbackData.put("userRole", userRole);

                db.collection("feedback")
                        .add(feedbackData)
                        .addOnSuccessListener(documentReference -> {
                            if (rating == 5f && receiverUserId != null) {
                                FirebaseFirestore.getInstance()
                                        .collection("users")
                                        .document(receiverUserId)
                                        .update("lovedBadgeCount", com.google.firebase.firestore.FieldValue.increment(1));
                                BadgeManager.getInstance(requireContext()).awardLovedBadge(receiverUserId);
                            }
                            db.collection("users")
                                    .document(currentUserId)
                                    .collection("notifications")
                                    .document(notificationId)
                                    .update("feedbackProvided", true)
                                    .addOnSuccessListener(aVoid -> {
                                        Toast.makeText(getContext(), "Thank you for your feedback!", Toast.LENGTH_SHORT).show();
                                        updateRating(userRole);
                                    });
                        })
                        .addOnFailureListener(e -> {
                            Toast.makeText(getContext(), "Error submitting feedback", Toast.LENGTH_SHORT).show();
                        });

                checkForTopUserBadge(receiverUserId);
            }
        });


    }
    private void checkForTopUserBadge(String userId) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();

        db.collection("feedback")
                .whereEqualTo("receiverUserId", userId)
                .get()
                .addOnSuccessListener(snapshot -> {
                    int count = snapshot.size();
                    float total = 0f;

                    for (DocumentSnapshot doc : snapshot) {
                        Number rating = doc.getDouble("rating");
                        if (rating != null) total += rating.floatValue();
                    }

                    float average = (count > 0) ? total / count : 0;

                    if (count >= 5 && average >= 4.5f) {
                        BadgeManager.getInstance(getContext()).awardTopUserBadge(userId);
                    }
                });
    }


    private void updateRating(String userRole) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();

        if ("buyer".equals(userRole)) {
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

        updateProductRating(productId);
    }

    private void updateUserRating(String userId) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();

        db.collection("feedback")
                .whereEqualTo("receiverUserId", userId)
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

                        db.collection("products")
                                .document(productId)
                                .update("rating", averageRating);
                    }
                });
    }
}
