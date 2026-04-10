package com.example.aplicatielicenta.adapters;

import android.content.Intent;
import android.util.Log;
import java.util.Arrays;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.location.Location;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.example.aplicatielicenta.main.EditProductActivity;
import com.example.aplicatielicenta.main.UserProfileActivity;
import com.example.aplicatielicenta.product.ProductDetailActivity;
import com.example.aplicatielicenta.R;
import com.example.aplicatielicenta.models.Product;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class ProductAdapter extends RecyclerView.Adapter<ProductAdapter.ProductViewHolder> {

    private List<Product> productList;
    private Set<String> favoriteProducts = new HashSet<>();
    private double userLatitude, userLongitude;
    private List<Product> originalProductList = new ArrayList<>();

    private String currentUserId;

    private boolean isInactiveMode;

    private OnFavoriteRemovedListener onFavoriteRemovedListener;

    public interface OnFavoriteRemovedListener {
        void onFavoriteRemoved(String productId);
    }

    public void setOnFavoriteRemovedListener(OnFavoriteRemovedListener listener) {
        this.onFavoriteRemovedListener = listener;
    }

    public ProductAdapter(List<Product> productList, double userLatitude, double userLongitude, boolean isInactiveMode) {
        this(productList, userLatitude, userLongitude);
        this.isInactiveMode = isInactiveMode;
    }

    public ProductAdapter(List<Product> productList, double userLatitude, double userLongitude) {
        this.productList = productList;
        this.userLatitude = userLatitude;
        this.userLongitude = userLongitude;
        this.currentUserId = FirebaseAuth.getInstance().getCurrentUser().getUid();

        Log.d("ProductAdapter", "ProductAdapter initialized, loading favorites...");
        loadFavorites();
    }



    @NonNull
    @Override
    public ProductViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.product_item, parent, false);
        return new ProductViewHolder(view);
    }


    @Override
    public void onBindViewHolder(@NonNull ProductViewHolder holder, int position) {
        Product product = productList.get(position);

        holder.titleTextView.setText(product.getTitle());
        Log.d("ProductAdapter", "Produs: " + product.getTitle() + " | Username: " + product.getUsername());

        if (product.getUsername() == null || product.getUsername().isEmpty()) {
            holder.usernameTextView.setText("Posted by: Unknown");
        } else {
            holder.usernameTextView.setText("Posted by: " + product.getUsername());
        }

        FirebaseFirestore db = FirebaseFirestore.getInstance();
        if (product.getUserId() != null) {
            holder.userRatingTextView.setVisibility(View.VISIBLE);
            holder.userRatingTextView.setText("Loading...");

            new Thread(() -> {
                db.collection("feedback")
                    .whereEqualTo("receiverUserId", product.getUserId())
                    .get()
                    .addOnSuccessListener(query -> {
                        if (holder.getAdapterPosition() != position) {
                            return;
                        }

                        int count = query.size();
                        if (count == 0) {
                            holder.itemView.post(() -> {
                                if (holder.getAdapterPosition() == position) {
                                    holder.userRatingTextView.setVisibility(View.VISIBLE);
                                    holder.userRatingTextView.setText("⭐ No feedback yet");
                                }
                            });
                            return;
                        }

                        float total = 0f;
                        for (QueryDocumentSnapshot doc : query) {
                            Double ratingVal = doc.getDouble("rating");
                            if (ratingVal != null) {
                                total += ratingVal;
                            }
                        }

                        float avg = total / count;
                        final String ratingText = String.format("⭐ %.1f (%d reviews)", avg, count);

                        holder.itemView.post(() -> {
                            if (holder.getAdapterPosition() == position) {
                                holder.userRatingTextView.setVisibility(View.VISIBLE);
                                holder.userRatingTextView.setText(ratingText);
                            }
                        });
                    })
                    .addOnFailureListener(e -> {
                        holder.itemView.post(() -> {
                            if (holder.getAdapterPosition() == position) {
                                holder.userRatingTextView.setVisibility(View.VISIBLE);
                                holder.userRatingTextView.setText("⭐ Feedback unavailable");
                            }
                        });
                    });
            }).start();
        } else {
            holder.userRatingTextView.setVisibility(View.GONE);
        }

        Log.d("ProductAdapter", "User Location: Lat = " + userLatitude + ", Lng = " + userLongitude);
        Log.d("ProductAdapter", "Product Location: Lat = " + product.getLatitude() + ", Lng = " + product.getLongitude());

        if (userLatitude != 0.0 && userLongitude != 0.0 &&
                product.getLatitude() != 0.0 && product.getLongitude() != 0.0) {
            double distance = calculateDistance(userLatitude, userLongitude, product.getLatitude(), product.getLongitude());
            Log.d("ProductAdapter", "Calculated Distance: " + distance + " km");
            holder.distanceTextView.setText(String.format("%.1f km", distance));
        } else {
            Log.e("ProductAdapter", "Locația utilizatorului sau a produsului este invalidă!");
            Log.e("ProductAdapter", "User: " + userLatitude + "," + userLongitude +
                    " | Product: " + product.getLatitude() + "," + product.getLongitude());
            holder.distanceTextView.setText("Distance unknown");
        }
        holder.itemView.setScaleX(0.97f);
        holder.itemView.setScaleY(0.97f);

        holder.itemView.postDelayed(() -> {
            holder.itemView.setScaleX(1f);
            holder.itemView.setScaleY(1f);
        }, 150);

        if (product.getUserId() != null && product.getUserId().equals(currentUserId)) {
            holder.editButton.setVisibility(View.VISIBLE);
            holder.favoriteButton.setVisibility(View.GONE);
            holder.editButton.setOnClickListener(v -> {
                Intent intent = new Intent(v.getContext(), EditProductActivity.class);
                intent.putExtra("PRODUCT_ID", product.getId());
                intent.putExtra("CATEGORY", product.getCategory());
                intent.putExtra("title", product.getTitle());
                intent.putExtra("description", product.getDescription());
                intent.putExtra("pickupTimes", product.getPickupTimes());
                intent.putExtra("pickupInstructions", product.getPickupInstructions());
                intent.putExtra("latitude", product.getLatitude());
                intent.putExtra("longitude", product.getLongitude());
                intent.putExtra("expirationDate", product.getExpirationDate());
                intent.putExtra("quantity", product.getQuantity());

                String listForDaysStr = product.getListForDays();
                if (listForDaysStr != null) {
                    intent.putExtra("listForDays", listForDaysStr);
                }

                if (product.getImageUrls() != null) {
                    intent.putStringArrayListExtra("imageUrls", new ArrayList<>(product.getImageUrls()));
                }

                v.getContext().startActivity(intent);
            });
        } else {
            holder.editButton.setVisibility(View.GONE);
            if (!isInactiveMode) {
                holder.favoriteButton.setVisibility(View.VISIBLE);
            }
        }

        if (product.getImageUrls() != null && !product.getImageUrls().isEmpty()) {

            String firstImageUrl = product.getImageUrls().get(0);
            Log.d("ProductAdapter", "Loading image: " + firstImageUrl);

            Glide.with(holder.itemView.getContext())
                    .load(firstImageUrl)
                    .placeholder(R.drawable.placeholder_image)
                    .error(R.drawable.error_image)
                    .dontAnimate()
                    .diskCacheStrategy(com.bumptech.glide.load.engine.DiskCacheStrategy.ALL)
                    .into(holder.productImageView);
        } else {
            Log.w("ProductAdapter", "No images available for product: " + product.getTitle());
            holder.productImageView.setImageResource(R.drawable.placeholder_image);
        }

        if (favoriteProducts.contains(product.getId())) {
            holder.favoriteButton.setImageResource(R.drawable.ic_star_filled);
        } else {
            holder.favoriteButton.setImageResource(R.drawable.ic_star_border);
        }

        holder.favoriteButton.setOnClickListener(v -> {
            String userId = FirebaseAuth.getInstance().getCurrentUser().getUid();

            Log.d("ProductAdapter", " Favorite button clicked for product: " + product.getTitle());
            Log.d("ProductAdapter", " Product ID: " + product.getId());
            Log.d("ProductAdapter", " Current favorite status: " + favoriteProducts.contains(product.getId()));
            debugFavoritesState();
            if (isProductExpired(product)) {
                Toast.makeText(holder.itemView.getContext(), "This product has expired and cannot be favorited", Toast.LENGTH_SHORT).show();
                if (favoriteProducts.contains(product.getId())) {
                    removeFromFavorites(product.getId(), holder);
                }
                return;
            }

            if (favoriteProducts.contains(product.getId())) {
                Log.d("ProductAdapter", "Removing from favorites: " + product.getTitle());
                removeFromFavorites(product.getId(), holder);
            } else {
                Log.d("ProductAdapter", "Adding to favorites: " + product.getTitle());
                addToFavorites(product, holder);
            }
        });

        holder.itemView.setOnClickListener(v -> {
            Intent intent = new Intent(v.getContext(), ProductDetailActivity.class);
            intent.putExtra("PRODUCT_ID", product.getId());

            intent.putExtra("title", product.getTitle());
            intent.putExtra("description", product.getDescription());

            if (product.getImageUrls() != null) {
                intent.putStringArrayListExtra("imageUrls", new ArrayList<>(product.getImageUrls()));
            } else {
                intent.putStringArrayListExtra("imageUrls", new ArrayList<>());
            }

            intent.putExtra("pickupTimes", product.getPickupTimes());
            intent.putExtra("latitude", product.getLatitude());
            intent.putExtra("longitude", product.getLongitude());
            intent.putExtra("username", product.getUsername());
            intent.putExtra("dateAdded", "1 day ago");

            v.getContext().startActivity(intent);
        });
        if (isInactiveMode) {
            holder.itemView.setAlpha(0.5f);
            holder.favoriteButton.setVisibility(View.GONE);
            holder.editButton.setVisibility(View.GONE);

            holder.usernameTextView.setText("Inactiv / Vândut");
            holder.distanceTextView.setText("Indisponibil");
        } else {
            holder.itemView.setAlpha(1.0f);
            holder.usernameTextView.setText("Posted by: " + product.getUsername());
            if (product.getUserId() != null && product.getUserId().equals(currentUserId)) {
                holder.editButton.setVisibility(View.VISIBLE);
                holder.favoriteButton.setVisibility(View.GONE);
            } else {
                holder.editButton.setVisibility(View.GONE);
                holder.favoriteButton.setVisibility(View.VISIBLE);
            }
        }
        holder.usernameTextView.setOnClickListener(v -> {
            Intent intent = new Intent(v.getContext(), UserProfileActivity.class);
            intent.putExtra("USER_ID", product.getUserId());
            v.getContext().startActivity(intent);
        });

        verifyFavoriteStateInFirebase(product.getId(), holder);
    }

    private void verifyFavoriteStateInFirebase(String productId, ProductViewHolder holder) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        String userId = FirebaseAuth.getInstance().getCurrentUser().getUid();

        Log.d("ProductAdapter", "Verifying favorite state in Firebase for product: " + productId);

        db.collection("favorites")
                .whereEqualTo("productId", productId)
                .whereEqualTo("userId", userId)
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    boolean existsInFirebase = !queryDocumentSnapshots.isEmpty();
                    boolean existsInMemory = favoriteProducts.contains(productId);

                    Log.d("ProductAdapter", "Firebase state: " + existsInFirebase + ", Memory state: " + existsInMemory);

                    if (existsInFirebase != existsInMemory) {
                        Log.w("ProductAdapter", "State mismatch detected! Syncing...");
                        if (existsInFirebase) {
                            favoriteProducts.add(productId);
                            holder.favoriteButton.setImageResource(R.drawable.ic_star_filled);
                        } else {
                            favoriteProducts.remove(productId);
                            holder.favoriteButton.setImageResource(R.drawable.ic_star_border);
                        }
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e("ProductAdapter", "Failed to verify favorite state", e);
                });
    }

    public void loadFavorites() {
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        String userId = FirebaseAuth.getInstance().getCurrentUser() != null ? FirebaseAuth.getInstance().getCurrentUser().getUid() : null;

        Log.d("ProductAdapter", "Starting loadFavorites");
        Log.d("ProductAdapter", " User ID: " + userId);

        if (userId == null) {
            Log.e("ProductAdapter", "User not logged in, can't load favorites");
            return;
        }

        db.collection("favorites")
                .whereEqualTo("userId", userId)
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    Log.d("ProductAdapter", "loadFavorites query successful, found " + queryDocumentSnapshots.size() + " favorites");

                    favoriteProducts.clear();
                    for (QueryDocumentSnapshot doc : queryDocumentSnapshots) {
                        String productId = doc.getString("productId");
                        if (productId != null) {
                            favoriteProducts.add(productId);
                            Log.d("ProductAdapter", "Added favorite: " + productId);
                        }
                    }

                    Log.d("ProductAdapter", "loadFavorites completed, total favorites: " + favoriteProducts.size());
                    notifyDataSetChanged();
                })
                .addOnFailureListener(e -> {
                    Log.e("ProductAdapter", "Failed to load favorites", e);
                });
    }

    private boolean isProductExpired(Product product) {
        try {
            if (product.getPostedAt() != null && product.getListForDays() != null) {
                String listForDays = product.getListForDays();
                if (listForDays.toLowerCase().contains("permanent")) {
                    return false;
                }
                String[] parts = listForDays.split(" ");
                if (parts.length > 0) {
                    int totalDaysListed = Integer.parseInt(parts[0]);

                    long postedTimeMillis = product.getPostedAt().toDate().getTime();
                    long currentTimeMillis = System.currentTimeMillis();
                    long elapsedMillis = currentTimeMillis - postedTimeMillis;

                    long totalListingMillis = totalDaysListed * 24 * 60 * 60 * 1000L;

                    return elapsedMillis > totalListingMillis;
                }
            }
            return false;
        } catch (Exception e) {
            Log.e("ProductAdapter", "Error checking if product is expired", e);
            return false;
        }
    }

    @Override
    public int getItemCount() {
        return productList.size();
    }

    public void updateList(List<Product> newList) {
        if (newList == null) {
            Log.e("ProductAdapter", " Lista de produse este null!");
            return;
        }

        Log.d("ProductAdapter", "Update list: primim " + newList.size() + " produse");
        List<Product> tempList = new ArrayList<>(newList);

        originalProductList.clear();
        originalProductList.addAll(tempList);

        productList.clear();
        productList.addAll(tempList);

        notifyDataSetChanged();

        Log.d("ProductAdapter", "Adapter updated with " + productList.size() + " items");
    }



    public void setUserLocation(double lat, double lng) {
        this.userLatitude = lat;
        this.userLongitude = lng;
        notifyDataSetChanged();
    }


    public void resetList() {
        productList.clear();
        productList.addAll(originalProductList);
        notifyDataSetChanged();
    }

    private void removeFromFavorites(String productId, ProductViewHolder holder) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        String userId = FirebaseAuth.getInstance().getCurrentUser().getUid();

        Log.d("ProductAdapter", "Starting removeFromFavorites for product: " + productId);
        Log.d("ProductAdapter", "User ID: " + userId);

        db.collection("favorites")
                .whereEqualTo("productId", productId)
                .whereEqualTo("userId", userId)
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    Log.d("ProductAdapter", "Query successful, found " + queryDocumentSnapshots.size() + " documents");

                    if (!queryDocumentSnapshots.isEmpty()) {
                        String favoriteDocId = queryDocumentSnapshots.getDocuments().get(0).getId();
                        Log.d("ProductAdapter", "🗑Deleting favorite document: " + favoriteDocId);

                        db.collection("favorites")
                                .document(favoriteDocId)
                                .delete()
                                .addOnSuccessListener(unused -> {
                                    Log.d("ProductAdapter", "Successfully deleted from Firebase");

                                    favoriteProducts.remove(productId);
                                    holder.favoriteButton.setImageResource(R.drawable.ic_star_border);

                                    if (onFavoriteRemovedListener != null) {
                                        onFavoriteRemovedListener.onFavoriteRemoved(productId);
                                    }

                                    Toast.makeText(holder.itemView.getContext(), "Removed from favorites", Toast.LENGTH_SHORT).show();
                                    Log.d("ProductAdapter", "removeFromFavorites completed successfully");

                                    loadFavorites();
                                })
                                .addOnFailureListener(e -> {
                                    Log.e("ProductAdapter", "Failed to delete from Firebase", e);
                                    Toast.makeText(holder.itemView.getContext(), "Failed to remove from favorites", Toast.LENGTH_SHORT).show();
                                });
                    } else {
                        Log.w("ProductAdapter", "No favorite document found to delete");
                        favoriteProducts.remove(productId);
                        holder.favoriteButton.setImageResource(R.drawable.ic_star_border);
                        Toast.makeText(holder.itemView.getContext(), "Removed from favorites", Toast.LENGTH_SHORT).show();
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e("ProductAdapter", "Failed to query favorites", e);
                    Toast.makeText(holder.itemView.getContext(), "Failed to process favorites", Toast.LENGTH_SHORT).show();
                });
    }

    private void addToFavorites(Product product, ProductViewHolder holder) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        String userId = FirebaseAuth.getInstance().getCurrentUser().getUid();

        Log.d("ProductAdapter", "Starting addToFavorites for product: " + product.getTitle());
        Log.d("ProductAdapter", "Product ID: " + product.getId());
        Log.d("ProductAdapter", "User ID: " + userId);

        HashMap<String, Object> favorite = new HashMap<>();
        favorite.put("productId", product.getId());
        favorite.put("title", product.getTitle());
        favorite.put("imageUrl", product.getImageUrls() != null && !product.getImageUrls().isEmpty() ?
                product.getImageUrls().get(0) : null);
        favorite.put("userId", userId);
        favorite.put("timestamp", System.currentTimeMillis());

        db.collection("favorites")
                .add(favorite)
                .addOnSuccessListener(documentReference -> {
                    Log.d("ProductAdapter", "Successfully added to Firebase with ID: " + documentReference.getId());

                    favoriteProducts.add(product.getId());
                    holder.favoriteButton.setImageResource(R.drawable.ic_star_filled);
                    Toast.makeText(holder.itemView.getContext(), "Added to favorites", Toast.LENGTH_SHORT).show();

                    Log.d("ProductAdapter", "addToFavorites completed successfully");

                    loadFavorites();
                })
                .addOnFailureListener(e -> {
                    Log.e("ProductAdapter", "Failed to add to Firebase", e);
                    Toast.makeText(holder.itemView.getContext(), "Failed to add to favorites", Toast.LENGTH_SHORT).show();
                });
    }

    private double calculateDistance(double userLat, double userLng, double productLat, double productLng) {
        float[] results = new float[1];
        Location.distanceBetween(userLat, userLng, productLat, productLng, results);
        return results[0] / 1000;
    }

    public void refreshFavoriteStatus(String productId) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        String userId = FirebaseAuth.getInstance().getCurrentUser() != null ? FirebaseAuth.getInstance().getCurrentUser().getUid() : null;

        if (userId == null) {
            Log.e("ProductAdapter", "User not logged in, can't refresh favorite status");
            return;
        }

        db.collection("favorites")
                .whereEqualTo("userId", userId)
                .whereEqualTo("productId", productId)
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    if (queryDocumentSnapshots.isEmpty()) {
                        favoriteProducts.remove(productId);
                    } else {
                        favoriteProducts.add(productId);
                    }
                    notifyDataSetChanged();
                })
                .addOnFailureListener(e -> Log.e("ProductAdapter", "Failed to refresh favorite status", e));
    }

    public void debugFavoritesState() {
        Log.d("ProductAdapter", "=== FAVORITES DEBUG STATE ===");
        Log.d("ProductAdapter", "Total favorites in memory: " + favoriteProducts.size());
        for (String productId : favoriteProducts) {
            Log.d("ProductAdapter", "Favorite: " + productId);
        }
        Log.d("ProductAdapter", "=== END DEBUG STATE ===");
    }

    public static class ProductViewHolder extends RecyclerView.ViewHolder {
        TextView titleTextView,usernameTextView, distanceTextView;
        ImageView productImageView;
        ImageButton favoriteButton;
        ImageButton editButton;
        TextView userRatingTextView;


        public ProductViewHolder(@NonNull View itemView) {
            super(itemView);
            titleTextView = itemView.findViewById(R.id.product_title);
            usernameTextView=itemView.findViewById(R.id.product_username);
            distanceTextView = itemView.findViewById(R.id.product_distance);
            productImageView = itemView.findViewById(R.id.product_image);
            favoriteButton = itemView.findViewById(R.id.btn_favorite);
            editButton = itemView.findViewById(R.id.btn_edit);
            userRatingTextView = itemView.findViewById(R.id.product_user_rating);
        }
    }
}