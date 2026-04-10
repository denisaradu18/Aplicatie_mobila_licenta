package com.example.aplicatielicenta.product;

import android.app.AlertDialog;
import android.content.Intent;
import android.location.Address;
import android.location.Geocoder;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.viewpager2.widget.ViewPager2;

import com.example.aplicatielicenta.R;
import com.example.aplicatielicenta.main.EditProductActivity;
import com.example.aplicatielicenta.main.UserProfileActivity;
import com.example.aplicatielicenta.models.BadgeManager;
import com.example.aplicatielicenta.transaction.TransactionChatActivity;
import com.example.aplicatielicenta.adapters.ImageSliderAdapter;
import com.google.android.material.tabs.TabLayout;
import com.google.android.material.tabs.TabLayoutMediator;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class ProductDetailActivity extends AppCompatActivity {

    private static final String TAG = "ProductDetailActivity";
    private ViewPager2 imageSlider;
    private ImageSliderAdapter imageAdapter;
    private ImageView backIcon, favoriteIcon, reportIcon;
    private TextView productTitle, productDescription, pickupTimes, location, username, addedDate, availabilityText, timeRemainingText;
    private Button requestButton;
    private TabLayout tabLayout;
    private ProgressBar progressBar;
    private FirebaseFirestore db;
    private FirebaseAuth auth;

    private String productId;
    private String productOwnerId;
    private String currentUserId;
    private TextView userFeedbackSummary;
    private TextView toolbarTitle;
    private boolean isFavorited = false;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_product_detail);

        db = FirebaseFirestore.getInstance();
        auth = FirebaseAuth.getInstance();
        currentUserId = auth.getCurrentUser().getUid();
        imageSlider = findViewById(R.id.imageSlider);
        tabLayout = findViewById(R.id.tabLayout);
        favoriteIcon = findViewById(R.id.favorite_icon);
        ImageView shareIcon = findViewById(R.id.share_icon);
        productTitle = findViewById(R.id.product_title);
        productDescription = findViewById(R.id.product_description);
        pickupTimes = findViewById(R.id.pickup_times);
        location = findViewById(R.id.location);
        username = findViewById(R.id.username);
        addedDate = findViewById(R.id.added_date);
        requestButton = findViewById(R.id.request_button);
        progressBar = findViewById(R.id.progressBar);
        userFeedbackSummary = findViewById(R.id.user_feedback_summary);
        availabilityText = findViewById(R.id.availability_text);
        timeRemainingText = findViewById(R.id.time_remaining_text);

        Toolbar toolbar = findViewById(R.id.toolbar);
        reportIcon = toolbar.findViewById(R.id.report_icon);
        toolbarTitle = toolbar.findViewById(R.id.toolbar_title);
        setSupportActionBar(toolbar);
        getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        getSupportActionBar().setDisplayShowTitleEnabled(false);
        toolbar.setNavigationOnClickListener(v -> finish());

        showLoading(true);
        Intent intent = getIntent();
        productId = intent.getStringExtra("PRODUCT_ID");

        if (productId != null) {
            Log.d(TAG, "Loading product with ID: " + productId + " from notification");
            loadProductFromFirestore();
            checkIfProductIsFavorited();
        } else {
            Toast.makeText(this, "Error: No product ID found.", Toast.LENGTH_SHORT).show();
            Log.e(TAG, "Error: No product ID found in intent");
            finish();
        }

        favoriteIcon.setOnClickListener(v -> {
            if (isFavorited) {
                removeFromFavorites();
            } else {
                addToFavorites();
            }
        });

        shareIcon.setOnClickListener(v -> showSocialSharingDialog());
        reportIcon.setOnClickListener(v -> showReportDialog());
        username.setOnClickListener(v -> {
            Intent intent2 = new Intent(ProductDetailActivity.this, UserProfileActivity.class);
            intent2.putExtra("USER_ID", productOwnerId);
            startActivity(intent2);
        });

    }

    private void loadProductFromFirestore() {
        db.collection("products").document(productId)
                .get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (documentSnapshot.exists()) {
                        Log.d(TAG, "Product data: " + documentSnapshot.getData());
                        displayProductData(documentSnapshot);
                        checkProductAvailability();
                        checkIfProductIsFavorited();

                    } else {
                        Log.e(TAG, "Product not found: " + productId);
                        Toast.makeText(this, "Product not found", Toast.LENGTH_SHORT).show();
                        finish();
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error loading product", e);
                    Toast.makeText(this, "Error loading product", Toast.LENGTH_SHORT).show();
                    finish();
                });
    }

    private void displayProductData(DocumentSnapshot document) {
        try {
            productOwnerId = document.getString("userId");
            if (productOwnerId == null || productOwnerId.isEmpty()) {
                Toast.makeText(this, "Error: Product owner unknown.", Toast.LENGTH_SHORT).show();
                return;
            }

            String title = document.getString("title");
            if (title != null) {
                toolbarTitle.setText(title);
            }

            productTitle.setText(document.getString("title"));
            productDescription.setText(document.getString("description"));
            pickupTimes.setText(document.getString("pickupTimes"));

            String usernameStr = document.getString("username");
            if (usernameStr != null && !usernameStr.isEmpty()) {
                username.setText("Posted by: " + usernameStr);
            } else {
                username.setText("Posted by: Unknown");
            }

            new Thread(() -> {
                loadUserFeedbackSummary(productOwnerId);
            }).start();

            com.google.firebase.Timestamp postedAt = document.getTimestamp("postedAt");
            if (postedAt != null) {
                long millis = postedAt.toDate().getTime();
                long now = System.currentTimeMillis();
                long diffMillis = now - millis;
                long days = diffMillis / (1000 * 60 * 60 * 24);

                String text = (days == 0) ? "Added today" :
                        (days == 1) ? "Added yesterday" :
                                "Added " + days + " days ago";
                addedDate.setText(text);
                String listForDays = document.getString("listForDays");
                if (listForDays != null && !listForDays.isEmpty()) {
                    calculateTimeRemaining(postedAt, listForDays);
                } else {
                    Log.d(TAG, "No listForDays data available, hiding time remaining");
                    timeRemainingText.setVisibility(View.GONE);
                }
            } else {
                addedDate.setText("Added date unknown");
                timeRemainingText.setVisibility(View.GONE);
            }

            Double latitude = document.getDouble("latitude");
            Double longitude = document.getDouble("longitude");
            if (latitude != null && longitude != null) {
                new Thread(() -> {
                    String address = getAddressFromCoordinates(latitude, longitude);
                    runOnUiThread(() -> {
                        try {
                            location.setText(address);
                        } catch (Exception e) {
                            Log.e(TAG, "Error setting location text", e);
                        }
                    });
                }).start();
            } else {
                location.setText("Unknown location");
            }

            new Thread(() -> {
                List<String> imageUrls = (List<String>) document.get("imageUrls");
                if (imageUrls == null || imageUrls.isEmpty()) {
                    imageUrls = new ArrayList<>();
                    imageUrls.add("https://via.placeholder.com/300");
                }

                List<String> finalImageUrls = imageUrls;
                runOnUiThread(() -> {
                    try {
                        imageAdapter = new ImageSliderAdapter(ProductDetailActivity.this, finalImageUrls);
                        imageSlider.setAdapter(imageAdapter);
                        new TabLayoutMediator(tabLayout, imageSlider, (tab, position) -> {
                        }).attach();
                    } catch (Exception e) {
                        Log.e(TAG, "Error setting up image slider", e);
                    }
                });
            }).start();

            showLoading(false);

            final String finalCategory = document.getString("category");
            if (currentUserId != null && currentUserId.equals(productOwnerId)) {
                Log.d(TAG, "Product belongs to current user. Setting edit mode.");
                favoriteIcon.setVisibility(View.GONE);
                reportIcon.setVisibility(View.GONE);
                requestButton.setText("Edit Product");

                requestButton.setOnClickListener(v -> {
                    try {
                        Intent intent = new Intent(ProductDetailActivity.this, EditProductActivity.class);
                        intent.putExtra("PRODUCT_ID", productId);
                        intent.putExtra("title", productTitle.getText().toString());
                        intent.putExtra("description", productDescription.getText().toString());
                        intent.putExtra("pickupTimes", pickupTimes.getText().toString());
                        Double latValue = document.getDouble("latitude");
                        Double lngValue = document.getDouble("longitude");
                        intent.putExtra("latitude", latValue != null ? latValue : 0.0);
                        intent.putExtra("longitude", lngValue != null ? lngValue : 0.0);

                        String pickupInstr = document.getString("pickupInstructions");
                        String expDate = document.getString("expirationDate");
                        String qty = document.getString("quantity");
                        String listDays = document.getString("listForDays");
                        String cat = document.getString("category");
                        String mainCat = document.getString("mainCategory");
                        String subCat = document.getString("subcategory");

                        intent.putExtra("pickupInstructions", pickupInstr != null ? pickupInstr : "");
                        intent.putExtra("expirationDate", expDate != null ? expDate : "");
                        intent.putExtra("quantity", qty != null ? qty : "");
                        intent.putExtra("listForDays", listDays != null ? listDays : "");
                        intent.putExtra("category", cat != null ? cat : "Food");
                        intent.putExtra("mainCategory", mainCat != null ? mainCat : "");
                        intent.putExtra("subcategory", subCat != null ? subCat : "");

                        ArrayList<String> imageUrlsList = new ArrayList<>();
                        List<String> urlsFromDoc = (List<String>) document.get("imageUrls");
                        if (urlsFromDoc != null) {
                            imageUrlsList.addAll(urlsFromDoc);
                        }
                        intent.putStringArrayListExtra("imageUrls", imageUrlsList);

                        startActivity(intent);
                    } catch (Exception e) {
                        Log.e(TAG, "Error launching edit activity", e);
                        Toast.makeText(ProductDetailActivity.this,
                                "Error: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    }
                });

            } else {
                Log.d(TAG, "Product belongs to another user. Setting request mode.");
                favoriteIcon.setVisibility(View.VISIBLE);
                reportIcon.setVisibility(View.VISIBLE);
                requestButton.setText("Request Product");

                requestButton.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        Log.d(TAG, "Request button clicked");
                        sendRequest();
                    }
                });

                requestButton.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        Log.d(TAG, "Request button clicked");
                        sendRequest();
                    }
                });
            }
        } catch (Exception e) {
            Log.e(TAG, "Error in displayProductData", e);
            Toast.makeText(this, "Error displaying product data", Toast.LENGTH_SHORT).show();
            showLoading(false);
        }
    }

    private void sendRequest() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_request_details, null);
        builder.setView(dialogView);

        EditText etPickupTimes = dialogView.findViewById(R.id.et_pickup_times);
        EditText etMessage = dialogView.findViewById(R.id.et_message);
        Button btnSend = dialogView.findViewById(R.id.btn_send_request);

        AlertDialog dialog = builder.create();
        dialog.show();

        btnSend.setOnClickListener(v -> {
            String pickupTimes = etPickupTimes.getText().toString().trim();
            String message = etMessage.getText().toString().trim();

            if (pickupTimes.isEmpty()) {
                Toast.makeText(this, "Please enter a pickup time.", Toast.LENGTH_SHORT).show();
                return;
            }

            String transactionId = db.collection("transactions").document().getId();
            long timestamp = System.currentTimeMillis();

            Map<String, Object> transaction = new HashMap<>();
            transaction.put("transactionId", transactionId);
            transaction.put("buyerId", currentUserId);
            transaction.put("sellerId", productOwnerId);
            transaction.put("productId", productId);
            transaction.put("timestamp", timestamp);
            transaction.put("status", "pending");
            transaction.put("requestedPickupTime", pickupTimes);
            transaction.put("initialMessage", message);


            List<String> participants = new ArrayList<>();
            participants.add(currentUserId);
            participants.add(productOwnerId);
            transaction.put("participants", participants);
            transaction.put("productTitle", productTitle.getText().toString());

            List<String> imageUrls = imageAdapter != null ? imageAdapter.getImageUrls() : new ArrayList<>();
            String firstImage = imageUrls.isEmpty() ? "https://via.placeholder.com/300" : imageUrls.get(0);
            transaction.put("productImageUrl", firstImage);

            String userText = username.getText().toString();
            String cleanUsername = userText.replace("Posted by: ", "").trim();
            transaction.put("otherUserId", productOwnerId);
            transaction.put("otherUsername", cleanUsername);

            String lastMsg = message.isEmpty() ? "Ai început o conversație" : message;
            transaction.put("lastMessage", lastMsg);
            transaction.put("lastMessageTimestamp", System.currentTimeMillis());

            db.collection("transactions").document(transactionId)
                    .set(transaction).addOnSuccessListener(unused -> {

                        sendInitialMessage(transactionId, message);

                        db.collection("users").document(currentUserId)
                                .get()
                                .addOnSuccessListener(userDoc -> {
                                    String buyerName = userDoc.getString("name");
                                    if (buyerName == null) buyerName = "A user";

                                    String fullMessage = buyerName + " has requested your product \"" + productTitle.getText().toString() + "\".\n"
                                            + "Pickup time: " + pickupTimes + "\n"
                                            + (message.isEmpty() ? "" : "Message: " + message);

                                    Map<String, Object> notification = new HashMap<>();
                                    notification.put("title", "New request received");
                                    notification.put("message", fullMessage);
                                    notification.put("pickupTime", pickupTimes);
                                    notification.put("timestamp", System.currentTimeMillis());
                                    notification.put("type", "request");
                                    notification.put("fromUserId", currentUserId);
                                    notification.put("toUserId", productOwnerId);
                                    notification.put("transactionId", transactionId);
                                    notification.put("read", false);
                                    notification.put("requestResponded", false);


                                    db.collection("users")
                                            .document(productOwnerId)
                                            .collection("notifications")
                                            .add(notification)
                                            .addOnSuccessListener(docRef -> {
                                                Log.d(TAG, "Request notification with details sent.");
                                                Toast.makeText(ProductDetailActivity.this, "Request sent!", Toast.LENGTH_SHORT).show();
                                                dialog.dismiss();
                                            })
                                            .addOnFailureListener(e -> {
                                                Log.e(TAG, "Failed to save detailed request notification", e);
                                                Toast.makeText(ProductDetailActivity.this, "Request sent but failed to notify seller", Toast.LENGTH_SHORT).show();
                                                dialog.dismiss();
                                            });

                                });


                    });
        });
    }

    private void sendInitialMessage(String transactionId, String messageText) {
        Map<String, Object> messageData = new HashMap<>();
        messageData.put("senderId", currentUserId);
        messageData.put("receiverId", productOwnerId);
        messageData.put("message", messageText);
        messageData.put("timestamp", System.currentTimeMillis());
        messageData.put("read", false);

        db.collection("transactions").document(transactionId).collection("messages")
                .add(messageData)
                .addOnSuccessListener(documentReference -> Log.d(TAG, "Initial message sent to chat"))
                .addOnFailureListener(e -> Log.e(TAG, "Failed to send initial message", e));
    }


    private void openChat(String transactionId) {
        Log.d(TAG, "Opening chat with transactionId: " + transactionId + " and receiverId: " + productOwnerId);

        if (transactionId == null || transactionId.isEmpty() || productOwnerId == null || productOwnerId.isEmpty()) {
            Toast.makeText(this, "Error: Invalid transaction details.", Toast.LENGTH_SHORT).show();
            return;
        }

        Intent intent = new Intent(this, TransactionChatActivity.class);
        intent.putExtra("transactionId", transactionId);
        intent.putExtra("receiverId", productOwnerId);
        startActivity(intent);
    }

    private void loadUserFeedbackSummary(String userId) {
        runOnUiThread(() -> {
            userFeedbackSummary.setText("Loading feedback...");
            userFeedbackSummary.setVisibility(View.VISIBLE);
        });
        db.collection("feedback")
                .whereEqualTo("receiverUserId", userId)
                .get()
                .addOnSuccessListener(querySnapshot -> {
                    int count = querySnapshot.size();

                    if (count == 0) {
                        runOnUiThread(() -> userFeedbackSummary.setText("⭐ No feedback yet"));
                        return;
                    }

                    float totalRating = 0f;
                    for (DocumentSnapshot doc : querySnapshot.getDocuments()) {
                        Number rating = doc.getDouble("rating");
                        if (rating != null) {
                            totalRating += rating.floatValue();
                        }
                    }

                    final float avgRating = count > 0 ? totalRating / count : 0;
                    final int finalCount = count;

                    runOnUiThread(() -> {
                        try {
                            if (finalCount > 0) {
                                userFeedbackSummary.setText(String.format(Locale.getDefault(),
                                        "⭐ %.1f (%d reviews)", avgRating, finalCount));
                            } else {
                                userFeedbackSummary.setText("⭐ No feedback yet");
                            }
                        } catch (Exception e) {
                            Log.e(TAG, "Error updating feedback UI", e);
                        }
                    });

                    Log.d(TAG, "User feedback loaded: " + count + " reviews, avg rating: " +
                            (count > 0 ? totalRating / count : 0));
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error loading user feedback", e);
                    runOnUiThread(() -> userFeedbackSummary.setText("⭐ Feedback unavailable"));
                });
    }

    private void showReportDialog() {
        final String[] reasons = {"Food safety", "Wrong category", "Offensive", "Other"};

        View dialogView = getLayoutInflater().inflate(R.layout.dialog_report_product, null);
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setView(dialogView);

        AlertDialog dialog = builder.create();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }
        RadioGroup radioGroup = dialogView.findViewById(R.id.report_reason_group);
        RadioButton reasonSafety = dialogView.findViewById(R.id.reason_safety);
        RadioButton reasonCategory = dialogView.findViewById(R.id.reason_category);
        RadioButton reasonOffensive = dialogView.findViewById(R.id.reason_offensive);
        RadioButton reasonOther = dialogView.findViewById(R.id.reason_other);
        EditText otherReasonInput = dialogView.findViewById(R.id.other_reason);
        Button btnCancel = dialogView.findViewById(R.id.btn_cancel);
        Button btnSubmit = dialogView.findViewById(R.id.btn_submit);
        reasonOther.setOnCheckedChangeListener((buttonView, isChecked) -> {
            otherReasonInput.setVisibility(isChecked ? View.VISIBLE : View.GONE);
        });

        btnSubmit.setOnClickListener(v -> {
            int selectedId = radioGroup.getCheckedRadioButtonId();
            String reason;

            if (selectedId == R.id.reason_safety) {
                reason = "Food safety concerns";
            } else if (selectedId == R.id.reason_category) {
                reason = "Wrong category";
            } else if (selectedId == R.id.reason_offensive) {
                reason = "Offensive content";
            } else if (selectedId == R.id.reason_other) {
                String customReason = otherReasonInput.getText().toString().trim();
                if (customReason.isEmpty()) {
                    otherReasonInput.setError("Please specify a reason");
                    return;
                }
                reason = customReason;
            } else {
                Toast.makeText(this, "Please select a reason", Toast.LENGTH_SHORT).show();
                return;
            }

            sendReport(reason);
            dialog.dismiss();
        });
        btnCancel.setOnClickListener(v -> dialog.dismiss());

        dialog.show();
    }

    private void sendReport(String reason) {
        db.collection("reports")
                .whereEqualTo("productId", productId)
                .whereEqualTo("reportedBy", currentUserId)
                .get()
                .addOnSuccessListener(snapshot -> {
                    if (!snapshot.isEmpty()) {
                        Toast.makeText(this, "You already reported this product.", Toast.LENGTH_SHORT).show();
                        return;
                    }

                    Map<String, Object> report = new HashMap<>();
                    report.put("productId", productId);
                    report.put("reportedBy", currentUserId);
                    report.put("reason", reason);
                    report.put("timestamp", System.currentTimeMillis());

                    db.collection("reports")
                            .add(report)
                            .addOnSuccessListener(ref -> {
                                Toast.makeText(this, "Report submitted", Toast.LENGTH_SHORT).show();
                                Log.d(TAG, "Report saved: " + reason);
                            })
                            .addOnFailureListener(e -> {
                                Toast.makeText(this, "Failed to save report", Toast.LENGTH_SHORT).show();
                                Log.e(TAG, "Failed to save report", e);
                            });
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(this, "Error checking previous reports", Toast.LENGTH_SHORT).show();
                    Log.e(TAG, "Failed to check existing reports", e);
                });
    }

    private String getAddressFromCoordinates(double latitude, double longitude) {
        Geocoder geocoder = new Geocoder(this, Locale.getDefault());
        try {
            List<Address> addresses = geocoder.getFromLocation(latitude, longitude, 1);
            if (!addresses.isEmpty()) {
                return addresses.get(0).getAddressLine(0);
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
        return "Unknown location";
    }

    private void checkProductAvailability() {
        db.collection("transactions")
                .whereEqualTo("productId", productId)
                .whereIn("status", Arrays.asList("accepted", "completed"))
                .get()
                .addOnSuccessListener(querySnapshot -> {
                    final boolean isAvailable = querySnapshot.isEmpty();
                    runOnUiThread(() -> {
                        try {
                            availabilityText.setText(isAvailable ? "Available" : "Not Available");
                            availabilityText.setTextColor(isAvailable ? getResources().getColor(R.color.green) : getResources().getColor(R.color.red));

                            if (requestButton != null) {
                                requestButton.setEnabled(isAvailable);
                            }
                        } catch (Exception e) {
                            Log.e(TAG, "Error updating availability UI", e);
                        }
                    });
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error checking product availability", e);
                });
    }

    private void showLoading(boolean isLoading) {
        if (progressBar != null) {
            progressBar.setVisibility(isLoading ? View.VISIBLE : View.GONE);
        }
        int visibility = isLoading ? View.INVISIBLE : View.VISIBLE;
        productTitle.setVisibility(visibility);
        productDescription.setVisibility(visibility);
        pickupTimes.setVisibility(visibility);
        location.setVisibility(visibility);
        username.setVisibility(visibility);
        addedDate.setVisibility(visibility);
        requestButton.setVisibility(visibility);
        availabilityText.setVisibility(visibility);
    }


    private void showSocialSharingDialog() {
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_social_sharing, null);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(dialogView)
                .create();

        String productName = productTitle.getText().toString();
        String productDesc = productDescription.getText().toString();
        String shareText = "Check out this item: " + productName + "\n\n"
                + productDesc + "\n\n"
                + "📍 " + location.getText().toString() + "\n\n"
                + " Available on Licență App!";

        dialogView.findViewById(R.id.facebook_share).setOnClickListener(v -> {
            shareToFacebook(shareText);
            dialog.dismiss();
        });

        dialogView.findViewById(R.id.twitter_share).setOnClickListener(v -> {
            shareToTwitter(shareText);
            dialog.dismiss();
        });

        dialogView.findViewById(R.id.instagram_share).setOnClickListener(v -> {
            shareToInstagram(shareText);
            dialog.dismiss();
        });

        dialogView.findViewById(R.id.whatsapp_share).setOnClickListener(v -> {
            shareToWhatsApp(shareText);
            dialog.dismiss();
        });

        dialogView.findViewById(R.id.email_share).setOnClickListener(v -> {
            shareViaEmail(shareText, productName);
            dialog.dismiss();
        });

        dialogView.findViewById(R.id.more_options).setOnClickListener(v -> {
            shareViaGeneral(shareText);
            dialog.dismiss();
        });

        dialog.show();
    }

    private void shareToFacebook(String text) {
        try {
            Intent intent = new Intent(Intent.ACTION_SEND);
            intent.setType("text/plain");
            intent.putExtra(Intent.EXTRA_TEXT, text);
            intent.setPackage("com.facebook.katana");
            if (intent.resolveActivity(getPackageManager()) != null) {
                startActivity(intent);
            } else {
                String facebookUrl = "https://www.facebook.com/sharer/sharer.php?u=" +
                        "https://play.google.com/store/apps/details?id=" + getPackageName();
                Intent browserIntent = new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(facebookUrl));
                startActivity(browserIntent);
            }
        } catch (Exception e) {
            Toast.makeText(this, "Unable to share to Facebook", Toast.LENGTH_SHORT).show();
            Log.e(TAG, "Facebook sharing error", e);
            shareViaGeneral(text);
        }
    }
    private void shareToTwitter(String text) {
        try {
            Intent intent = new Intent(Intent.ACTION_SEND);
            intent.setType("text/plain");
            intent.putExtra(Intent.EXTRA_TEXT, text);
            intent.setPackage("com.twitter.android");
            if (intent.resolveActivity(getPackageManager()) != null) {
                startActivity(intent);
            } else {
                String tweetUrl = "https://twitter.com/intent/tweet?text=" +
                        android.net.Uri.encode(text);
                Intent browserIntent = new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(tweetUrl));
                startActivity(browserIntent);
            }
        } catch (Exception e) {
            Toast.makeText(this, "Unable to share to Twitter", Toast.LENGTH_SHORT).show();
            Log.e(TAG, "Twitter sharing error", e);
            shareViaGeneral(text);
        }
    }
    private void shareToInstagram(String text) {
        try {
            copyToClipboard(text);
            Toast.makeText(this, "Text copied! Now open Instagram to paste", Toast.LENGTH_LONG).show();
            Intent intent = getPackageManager().getLaunchIntentForPackage("com.instagram.android");
            if (intent != null) {
                startActivity(intent);
            } else {
                Toast.makeText(this, "Instagram not installed", Toast.LENGTH_SHORT).show();
            }
        } catch (Exception e) {
            Toast.makeText(this, "Unable to prepare Instagram sharing", Toast.LENGTH_SHORT).show();
            Log.e(TAG, "Instagram sharing error", e);
        }
    }
    private void shareViaEmail(String text, String subject) {
        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType("message/rfc822");
        intent.putExtra(Intent.EXTRA_SUBJECT, "Check out this product: " + subject);
        intent.putExtra(Intent.EXTRA_TEXT, text);

        try {
            startActivity(Intent.createChooser(intent, "Send email using..."));
        } catch (android.content.ActivityNotFoundException e) {
            Toast.makeText(this, "No email clients installed", Toast.LENGTH_SHORT).show();
            shareViaGeneral(text);
        }
    }

    private void copyToClipboard(String text) {
        android.content.ClipboardManager clipboard = (android.content.ClipboardManager)
                getSystemService(CLIPBOARD_SERVICE);
        android.content.ClipData clip = android.content.ClipData.newPlainText("Product Details", text);

        if (clipboard != null) {
            clipboard.setPrimaryClip(clip);
            Toast.makeText(this, "Copied to clipboard", Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(this, "Unable to copy to clipboard", Toast.LENGTH_SHORT).show();
        }
    }

    private void shareViaGeneral(String text) {
        Intent shareIntent = new Intent(Intent.ACTION_SEND);
        shareIntent.setType("text/plain");
        shareIntent.putExtra(Intent.EXTRA_SUBJECT, "Check out this amazing product");
        shareIntent.putExtra(Intent.EXTRA_TEXT, text);
        startActivity(Intent.createChooser(shareIntent, "Share via..."));
    }
    private void shareToWhatsApp(String text) {
        try {
            Intent intent = new Intent(Intent.ACTION_SEND);
            intent.setType("text/plain");
            intent.putExtra(Intent.EXTRA_TEXT, text);

            intent.setPackage("com.whatsapp");

            if (intent.resolveActivity(getPackageManager()) != null) {
                startActivity(intent);
            } else {
                Toast.makeText(this, "WhatsApp not installed", Toast.LENGTH_SHORT).show();
                shareViaGeneral(text);
            }
        } catch (Exception e) {
            Toast.makeText(this, "Unable to share to WhatsApp", Toast.LENGTH_SHORT).show();
            Log.e(TAG, "WhatsApp sharing error", e);
            shareViaGeneral(text);
        }
    }

    private void checkIfProductIsFavorited() {
        if (currentUserId == null || productId == null) {
            Log.e(TAG, "Cannot check favorites: currentUserId or productId is null");
            return;
        }

        db.collection("favorites")
                .whereEqualTo("userId", currentUserId)
                .whereEqualTo("productId", productId)
                .get()
                .addOnSuccessListener(querySnapshot -> {
                    isFavorited = !querySnapshot.isEmpty();
                    Log.d(TAG, "Product is favorited: " + isFavorited);
                    runOnUiThread(() -> {
                        if (isFavorited) {
                            favoriteIcon.setImageResource(R.drawable.favorite_btn_filled);
                        } else {
                            favoriteIcon.setImageResource(R.drawable.favorite_btn_outline);
                        }
                    });
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error checking favorites status", e);
                });
    }

    private void addToFavorites() {
        Map<String, Object> favoriteData = new HashMap<>();
        favoriteData.put("userId", currentUserId);
        favoriteData.put("productId", productId);
        favoriteData.put("timestamp", System.currentTimeMillis());

        db.collection("favorites")
                .add(favoriteData)
                .addOnSuccessListener(aVoid -> {
                    isFavorited = true;
                    runOnUiThread(() -> {
                        favoriteIcon.setImageResource(R.drawable.favorite_btn_filled);
                    });
                    Toast.makeText(ProductDetailActivity.this, "Added to favorites", Toast.LENGTH_SHORT).show();
                    if (!currentUserId.equals(productOwnerId)) {
                        BadgeManager.getInstance(ProductDetailActivity.this).incrementReceivedLikes();
                    }
                    sendFavoriteNotification();
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error adding to favorites", e);
                    Toast.makeText(ProductDetailActivity.this, "Failed to add to favorites", Toast.LENGTH_SHORT).show();
                });
    }

    private void removeFromFavorites() {
        Log.d(TAG, "Starting removeFromFavorites in ProductDetailActivity");
        Log.d(TAG, "Product ID: " + productId);
        Log.d(TAG, "Current User ID: " + currentUserId);

        db.collection("favorites")
                .whereEqualTo("userId", currentUserId)
                .whereEqualTo("productId", productId)
                .get()
                .addOnSuccessListener(querySnapshot -> {
                    Log.d(TAG, "Query successful, found " + querySnapshot.size() + " documents");

                    if (!querySnapshot.isEmpty()) {
                        String docId = querySnapshot.getDocuments().get(0).getId();
                        Log.d(TAG, "🗑Deleting favorite document: " + docId);

                        db.collection("favorites")
                                .document(docId)
                                .delete()
                                .addOnSuccessListener(aVoid -> {
                                    isFavorited = false;
                                    runOnUiThread(() -> {
                                        favoriteIcon.setImageResource(R.drawable.favorite_btn_outline);
                                    });
                                    Toast.makeText(ProductDetailActivity.this, "Removed from favorites", Toast.LENGTH_SHORT).show();
                                    Log.d(TAG, "removeFromFavorites completed successfully");
                                })
                                .addOnFailureListener(e -> {
                                    Log.e(TAG, "Error removing from favorites", e);
                                    Toast.makeText(ProductDetailActivity.this, "Failed to remove from favorites", Toast.LENGTH_SHORT).show();
                                });
                    } else {
                        Log.w(TAG, "No favorite document found to delete");
                        Toast.makeText(ProductDetailActivity.this, "Product is not favorited", Toast.LENGTH_SHORT).show();
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, " Error removing from favorites", e);
                    Toast.makeText(ProductDetailActivity.this, "Failed to remove from favorites", Toast.LENGTH_SHORT).show();
                });
    }

    private void sendFavoriteNotification() {
        if (!currentUserId.equals(productOwnerId)) {
            Map<String, Object> notification = new HashMap<>();
            notification.put("title", "Your product was favorited");
            notification.put("message", "Someone added your product \"" + productTitle.getText().toString() + "\" to their favorites.");
            notification.put("timestamp", System.currentTimeMillis());
            notification.put("type", "favorite");
            notification.put("productId", productId);
            notification.put("fromUserId", currentUserId);
            notification.put("read", false);

            db.collection("users")
                    .document(productOwnerId)
                    .collection("notifications")
                    .add(notification)
                    .addOnSuccessListener(documentReference ->
                            Log.d(TAG, " Favorite notification sent to product owner."))
                    .addOnFailureListener(e ->
                            Log.e(TAG, " Failed to send favorite notification", e));
        }
    }

    private void calculateTimeRemaining(com.google.firebase.Timestamp postedAt, String listForDays) {
        try {
            Log.d(TAG, "Calculating time remaining - postedAt: " + postedAt + ", listForDays: " + listForDays);

            if (postedAt == null || listForDays == null || listForDays.isEmpty()) {
                Log.d(TAG, "Missing data for time calculation, hiding time remaining");
                timeRemainingText.setVisibility(View.GONE);
                return;
            }
            if (listForDays.toLowerCase().contains("permanent")) {
                Log.d(TAG, "Product is listed permanently");
                timeRemainingText.setText("Listed permanently");
                timeRemainingText.setTextColor(getResources().getColor(R.color.eco_text_primary));
                timeRemainingText.setVisibility(View.VISIBLE);
                return;
            }
            String[] parts = listForDays.split(" ");
            if (parts.length == 0) {
                Log.d(TAG, "Could not parse listForDays: " + listForDays);
                timeRemainingText.setVisibility(View.GONE);
                return;
            }

            int totalDaysListed = Integer.parseInt(parts[0]);
            Log.d(TAG, "Product is listed for " + totalDaysListed + " days");

            long postedTimeMillis = postedAt.toDate().getTime();
            long currentTimeMillis = System.currentTimeMillis();
            long elapsedMillis = currentTimeMillis - postedTimeMillis;

            long totalListingMillis = totalDaysListed * 24 * 60 * 60 * 1000L;
            long remainingMillis = totalListingMillis - elapsedMillis;

            Log.d(TAG, "Time calculation - elapsed: " + (elapsedMillis / (1000 * 60 * 60 * 24)) + " days, remaining: " + (remainingMillis / (1000 * 60 * 60 * 24)) + " days");

            if (remainingMillis <= 0) {
                Log.d(TAG, "Product listing has expired");
                timeRemainingText.setText("Listing has expired");
                timeRemainingText.setTextColor(getResources().getColor(R.color.red));
                timeRemainingText.setVisibility(View.VISIBLE);
                return;
            }

            long remainingDays = remainingMillis / (24 * 60 * 60 * 1000L);
            long remainingHours = (remainingMillis % (24 * 60 * 60 * 1000L)) / (60 * 60 * 1000L);
            long remainingMinutes = (remainingMillis % (60 * 60 * 1000L)) / (60 * 1000L);

            String timeText;
            int textColor;

            if (remainingDays > 7) {
                timeText = "📅 " + remainingDays + " days remaining";
                textColor = getResources().getColor(R.color.eco_text_primary);
            } else if (remainingDays > 1) {
                timeText = "📅 " + remainingDays + " days remaining";
                textColor = getResources().getColor(R.color.eco_warning);
            } else if (remainingDays == 1) {
                timeText = "📅 1 day and " + remainingHours + " hours remaining";
                textColor = getResources().getColor(R.color.eco_warning);
            } else if (remainingHours > 0) {
                timeText = "⏰ " + remainingHours + " hours and " + remainingMinutes + " minutes remaining";
                textColor = getResources().getColor(R.color.red);
            } else {
                timeText = "⏰ " + remainingMinutes + " minutes remaining";
                textColor = getResources().getColor(R.color.red);
            }

            Log.d(TAG, "Time remaining text: " + timeText);
            timeRemainingText.setText(timeText);
            timeRemainingText.setTextColor(textColor);
            timeRemainingText.setVisibility(View.VISIBLE);

        } catch (Exception e) {
            Log.e(TAG, "Error calculating time remaining", e);
            timeRemainingText.setVisibility(View.GONE);
        }
    }
}
