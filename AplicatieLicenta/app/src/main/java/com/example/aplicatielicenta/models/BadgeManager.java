package com.example.aplicatielicenta.models;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;
import android.view.Window;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;

import com.example.aplicatielicenta.R;
import com.example.aplicatielicenta.models.Badge;
import com.google.android.gms.tasks.OnSuccessListener;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Map;


public class BadgeManager {
    private static final String PREFS_NAME = "BadgePreferences";
    private static BadgeManager instance;
    private final SharedPreferences prefs;
    private final Context context;
    private List<Badge> badgeList;
    private static final String KEY_LAST_STREAK_DATE = "last_streak_date";
    private FirebaseFirestore db;
    private FirebaseAuth auth;
    private String currentUserId;

    public interface BadgeUpdateListener {
        void onBadgeUpdated(Badge badge, boolean newlyEarned);
    }

    private List<BadgeUpdateListener> listeners = new ArrayList<>();

    private BadgeManager(Context context) {
        this.context = context.getApplicationContext();
        this.prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        this.db = FirebaseFirestore.getInstance();
        this.auth = FirebaseAuth.getInstance();

        updateCurrentUser();
        if (currentUserId != null) {
            loadBadgesFromFirebase();
        } else {
            initializeBadges();
        }
    }

    public static synchronized BadgeManager getInstance(Context context) {
        if (instance == null) {
            instance = new BadgeManager(context);
        } else {
            instance.updateCurrentUser();
        }
        return instance;
    }

    public void addListener(BadgeUpdateListener listener) {
        if (!listeners.contains(listener)) {
            listeners.add(listener);
        }
    }

    public void removeListener(BadgeUpdateListener listener) {
        listeners.remove(listener);
    }

    private void initializeBadges() {
        badgeList = new ArrayList<>();

        badgeList.add(new Badge("recycler", "Recycler",
                "Post at least 5 products to earn this badge.",
                prefs.getBoolean("badge_recycler_earned", false),
                prefs.getInt("badge_recycler_progress", 0),
                5, R.drawable.ic_badge_recycler));

        badgeList.add(new Badge("sharer", "Sharer",
                "Complete 5 successful transactions to earn this badge.",
                prefs.getBoolean("badge_sharer_earned", false),
                prefs.getInt("badge_sharer_progress", 0),
                5, R.drawable.ic_badge_sharer));

        badgeList.add(new Badge("loved", "Loved",
                "Receive a 5-star review from another user.",
                prefs.getBoolean("badge_loved_earned", false),
                prefs.getInt("badge_loved_progress", 0),
                1, R.drawable.ic_badge_favorite));

        badgeList.add(new Badge("streak", "Streak",
                "Use the app for 7 consecutive days.",
                prefs.getBoolean("badge_streak_earned", false),
                prefs.getInt("badge_streak_progress", 0),
                7, R.drawable.ic_badge_streak));

        badgeList.add(new Badge("topuser", "Top User",
                "Be among the top 10% most active users.",
                prefs.getBoolean("badge_topuser_earned", false),
                prefs.getInt("badge_topuser_progress", 0),
                1, R.drawable.ic_badge_topuser));

        badgeList.add(new Badge("impact", "Impact Maker",
                "Complete 10 successful transactions.",
                prefs.getBoolean("badge_impact_earned", false),
                prefs.getInt("badge_impact_progress", 0),
                10, R.drawable.ic_badge_impact));

        if (currentUserId != null) {
            saveBadgesToFirebase();
        }
    }


    private void loadBadgesFromFirebase() {
        updateCurrentUser();

        if (currentUserId == null) {
            initializeBadges();
            return;
        }

        db.collection("badges")
                .document(currentUserId)
                .get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (documentSnapshot.exists()) {
                        try {
                            badgeList = new ArrayList<>();

                            Map<String, Object> badgesData = documentSnapshot.getData();
                            if (badgesData != null) {
                                for (String badgeId : badgesData.keySet()) {
                                    if (badgesData.get(badgeId) instanceof Map) {
                                        Map<String, Object> badgeData = (Map<String, Object>) badgesData.get(badgeId);
                                        String title = (String) badgeData.get("title");
                                        String description = (String) badgeData.get("description");
                                        boolean isEarned = badgeData.containsKey("isEarned") ?
                                                (boolean) badgeData.get("isEarned") : false;
                                        long progress = badgeData.containsKey("progress") ?
                                                (long) badgeData.get("progress") : 0;
                                        long maxProgress = badgeData.containsKey("maxProgress") ?
                                                (long) badgeData.get("maxProgress") : 1;
                                        String category = (String) badgeData.getOrDefault("category", "Other");

                                        int iconResource = getBadgeIconResource(badgeId);

                                        Badge badge = new Badge(
                                                badgeId,
                                                title,
                                                description,
                                                isEarned,
                                                (int) progress,
                                                (int) maxProgress,
                                                iconResource,
                                                category);

                                        badgeList.add(badge);

                                        SharedPreferences.Editor editor = prefs.edit();
                                        editor.putBoolean("badge_" + badgeId + "_earned", isEarned);
                                        editor.putInt("badge_" + badgeId + "_progress", (int) progress);
                                        editor.apply();
                                    }
                                }

                                Log.d("BadgeManager", "Loaded " + badgeList.size() + " badges from Firebase");
                                for (BadgeUpdateListener listener : listeners) {
                                    for (Badge badge : badgeList) {
                                        listener.onBadgeUpdated(badge, false);
                                    }
                                }
                                return;
                            }
                        } catch (Exception e) {
                            Log.e("BadgeManager", "Error parsing badges from Firebase", e);
                        }
                    }

                    initializeBadges();
                })
                .addOnFailureListener(e -> {
                    Log.e("BadgeManager", "Error loading badges from Firebase", e);
                    initializeBadges();
                });
    }

    private void saveBadgesToFirebase() {
        updateCurrentUser();

        if (currentUserId == null || badgeList == null || badgeList.isEmpty()) {
            Log.e("BadgeManager", "Cannot save badges: no user logged in or badge list is empty");
            return;
        }

        Map<String, Object> badgesMap = new HashMap<>();

        for (Badge badge : badgeList) {
            Map<String, Object> badgeData = new HashMap<>();
            badgeData.put("title", badge.getTitle());
            badgeData.put("description", badge.getDescription());
            badgeData.put("isEarned", badge.isEarned());
            badgeData.put("progress", badge.getProgress());
            badgeData.put("maxProgress", badge.getMaxProgress());
            badgeData.put("category", badge.getCategory());

            badgesMap.put(badge.getId(), badgeData);
        }

        db.collection("badges")
                .document(currentUserId)
                .set(badgesMap, SetOptions.merge())
                .addOnSuccessListener(aVoid -> {
                    Log.d("BadgeManager", "Badges saved to Firebase successfully");
                })
                .addOnFailureListener(e -> {
                    Log.e("BadgeManager", "Error saving badges to Firebase", e);
                });
    }

    private int getBadgeIconResource(String badgeId) {
        switch (badgeId) {
            case "recycler":
                return R.drawable.ic_badge_recycler;
            case "sharer":
                return R.drawable.ic_badge_sharer;
            case "loved":
                return R.drawable.ic_badge_favorite;
            case "streak":
                return R.drawable.ic_badge_streak;
            case "topuser":
                return R.drawable.ic_badge_topuser;
            case "impact":
                return R.drawable.ic_badge_impact;
            default:
                return R.drawable.ic_badge_favorite;
        }
    }

    public List<Badge> getAllBadges() {
        return badgeList;
    }

    public void awardTopUserBadge(String userId) {
        FirebaseFirestore.getInstance()
                .collection("users")
                .document(userId)
                .update("topUserBadge", true)
                .addOnSuccessListener(aVoid -> Log.d("Badge", " Top User badge granted"))
                .addOnFailureListener(e -> Log.e("Badge", " Failed to grant Top User badge", e));
    }

    public Badge getBadgeById(String badgeId) {
        if (badgeList == null) {
            Log.e("BadgeManager", "badgeList is null");
            return null;
        }
        for (Badge badge : badgeList) {
            if (badge.getId().equals(badgeId)) {
                return badge;
            }
        }
        return null;
    }

    public int getEarnedBadgesCount() {
        if (badgeList == null) {
            Log.e("BadgeManager", "badgeList is null");
            return 0;
        }
        int count = 0;
        for (Badge badge : badgeList) {
            if (badge.isEarned()) {
                count++;
            }
        }
        return count;
    }


    public void incrementBadgeProgress(String badgeId, int increment) {
        Badge badge = getBadgeById(badgeId);
        if (badge == null) return;

        if (badge.isEarned()) return;

        int currentProgress = badge.getProgress();
        int newProgress = Math.min(currentProgress + increment, badge.getMaxProgress());
        badge.setProgress(newProgress);

        boolean newlyEarned = false;
        if (newProgress >= badge.getMaxProgress() && !badge.isEarned()) {
            badge.setEarned(true);
            newlyEarned = true;
            showBadgeEarnedDialog(badge, context);
        }

        SharedPreferences.Editor editor = prefs.edit();
        editor.putInt("badge_" + badgeId + "_progress", newProgress);
        editor.putBoolean("badge_" + badgeId + "_earned", badge.isEarned());
        editor.apply();

        if (currentUserId != null) {
            updateBadgeInFirebase(badge);
        }

        for (BadgeUpdateListener listener : listeners) {
            listener.onBadgeUpdated(badge, newlyEarned);
        }
    }
    public void setBadgeProgress(String badgeId, int progress) {
        Badge badge = getBadgeById(badgeId);
        if (badge == null) return;

        if (badge.isEarned()) return;

        int newProgress = Math.min(progress, badge.getMaxProgress());
        badge.setProgress(newProgress);

        boolean newlyEarned = false;
        if (newProgress >= badge.getMaxProgress() && !badge.isEarned()) {
            badge.setEarned(true);
            newlyEarned = true;
            showBadgeEarnedDialog(badge, context);
        }
        SharedPreferences.Editor editor = prefs.edit();
        editor.putInt("badge_" + badgeId + "_progress", newProgress);
        editor.putBoolean("badge_" + badgeId + "_earned", badge.isEarned());
        editor.apply();

        if (currentUserId != null) {
            updateBadgeInFirebase(badge);
        }

        for (BadgeUpdateListener listener : listeners) {
            listener.onBadgeUpdated(badge, newlyEarned);
        }
    }

    public void awardBadge(String badgeId) {
        Badge badge = getBadgeById(badgeId);
        if (badge == null) return;

        if (badge.isEarned()) return;

        badge.setProgress(badge.getMaxProgress());
        badge.setEarned(true);

        SharedPreferences.Editor editor = prefs.edit();
        editor.putInt("badge_" + badgeId + "_progress", badge.getMaxProgress());
        editor.putBoolean("badge_" + badgeId + "_earned", true);
        editor.apply();

        if (currentUserId != null) {
            updateBadgeInFirebase(badge);
        }

        showBadgeEarnedDialog(badge, context);

        for (BadgeUpdateListener listener : listeners) {
            listener.onBadgeUpdated(badge, true);
        }
    }

    public void resetAllBadges() {
        SharedPreferences.Editor editor = prefs.edit();

        if (badgeList != null) {
            for (Badge badge : badgeList) {
                badge.setProgress(0);
                badge.setEarned(false);

                editor.putInt("badge_" + badge.getId() + "_progress", 0);
                editor.putBoolean("badge_" + badge.getId() + "_earned", false);
            }
        }

        editor.apply();

        if (currentUserId != null) {
            saveBadgesToFirebase();
        }

        if (badgeList != null) {
            for (Badge badge : badgeList) {
                for (BadgeUpdateListener listener : listeners) {
                    listener.onBadgeUpdated(badge, false);
                }
            }
        }
    }

    public void resetBadgesForUser(String userId) {
        if (userId == null) return;

        Map<String, Object> resetBadgesMap = new HashMap<>();

        String[] badgeIds = {"recycler", "sharer", "loved", "streak", "topuser", "impact"};
        String[] badgeTitles = {"Recycler", "Sharer", "Loved", "Streak", "Top User", "Impact Maker"};
        String[] badgeDescriptions = {
                "Post at least 5 products to earn this badge.",
                "Complete 5 successful transactions to earn this badge.",
                "Receive a 5-star review from another user.",
                "Use the app for 7 consecutive days.",
                "Be among the top 10% most active users.",
                "Complete 10 successful transactions."
        };
        int[] maxProgress = {5, 5, 1, 7, 1, 10};

        for (int i = 0; i < badgeIds.length; i++) {
            Map<String, Object> badgeData = new HashMap<>();
            badgeData.put("title", badgeTitles[i]);
            badgeData.put("description", badgeDescriptions[i]);
            badgeData.put("isEarned", false);
            badgeData.put("progress", 0);
            badgeData.put("maxProgress", maxProgress[i]);
            badgeData.put("category", "Community");

            resetBadgesMap.put(badgeIds[i], badgeData);
        }

        db.collection("badges")
                .document(userId)
                .set(resetBadgesMap)
                .addOnSuccessListener(aVoid -> {
                    Log.d("BadgeManager", "Badges reset for user: " + userId);
                })
                .addOnFailureListener(e -> {
                    Log.e("BadgeManager", "Error resetting badges for user: " + userId, e);
                });
    }

    public void showBadgeEarnedDialog(Badge badge, Context activityContext) {
        try {
            android.app.Dialog dialog = new android.app.Dialog(activityContext, android.R.style.Theme_Material_Light_Dialog_NoActionBar);
            dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
            dialog.setContentView(R.layout.dialog_badge_earned);
            dialog.setCancelable(false);
            ImageView badgeIcon = dialog.findViewById(R.id.iv_badge_icon);
            TextView badgeTitle = dialog.findViewById(R.id.tv_badge_title);
            TextView badgeDescription = dialog.findViewById(R.id.tv_badge_description);
            Button shareButton = dialog.findViewById(R.id.btn_share_badge);
            Button continueButton = dialog.findViewById(R.id.btn_continue);
            badgeIcon.setImageResource(badge.getIconResource());
            badgeTitle.setText(badge.getTitle());
            badgeDescription.setText(badge.getDescription());

            shareButton.setOnClickListener(v -> {
                String shareText = "I just earned the " + badge.getTitle() + " badge in FoodShare App! " +
                        badge.getDescription() + " #FoodShare #ReduceWaste";

                android.content.Intent shareIntent = new android.content.Intent(android.content.Intent.ACTION_SEND);
                shareIntent.setType("text/plain");
                shareIntent.putExtra(android.content.Intent.EXTRA_SUBJECT, "New Badge Earned!");
                shareIntent.putExtra(android.content.Intent.EXTRA_TEXT, shareText);
                activityContext.startActivity(android.content.Intent.createChooser(shareIntent, "Share badge via"));
            });

            continueButton.setOnClickListener(v -> dialog.dismiss());

            dialog.show();

            Animation pulseAnimation = AnimationUtils.loadAnimation(activityContext, R.anim.pulse_animation);
            badgeIcon.startAnimation(pulseAnimation);

        } catch (Exception e) {
            Toast.makeText(context,
                    "Congratulations! You earned the " + badge.getTitle() + " badge!",
                    Toast.LENGTH_LONG).show();
            Log.e("BadgeManager", "Error showing earned badge dialog", e);
        }
    }

    public void incrementRecycledItems() {
        incrementBadgeProgress("recycler", 1);
        Badge recyclerBadge = getBadgeById("recycler");
        if (recyclerBadge != null) {
            Log.d("BadgeManager", " Recycler progress updated: " + recyclerBadge.getProgress() + "/" + recyclerBadge.getMaxProgress());
        } else {
            Log.d("BadgeManager", " Recycler badge not found or not initialized yet");
        }
    }

    public void incrementSharedPosts() {
        incrementBadgeProgress("sharer", 1);
        Badge sharerBadge = getBadgeById("sharer");
        if (sharerBadge != null) {
            Log.d("BadgeManager", " Sharer progress updated: " + sharerBadge.getProgress() + "/" + sharerBadge.getMaxProgress());
        } else {
            Log.d("BadgeManager", " Sharer badge not found or not initialized yet");
        }
    }

    public void incrementDailyStreak() {
        String lastDate = prefs.getString(KEY_LAST_STREAK_DATE, "");
        String today = getTodayDateString();

        if (today.equals(lastDate)) {
            Log.d("BadgeManager", " Streak already updated today");
            return;
        }

        incrementBadgeProgress("streak", 1);

        Badge streakBadge = getBadgeById("streak");
        if (streakBadge != null) {
            Log.d("BadgeManager", " Streak progress updated: " + streakBadge.getProgress() + "/" + streakBadge.getMaxProgress());
        } else {
            Log.d("BadgeManager", " Streak badge not found or not initialized yet");
        }

        prefs.edit().putString(KEY_LAST_STREAK_DATE, today).apply();
    }

    private String getTodayDateString() {
        Calendar calendar = Calendar.getInstance();
        int year = calendar.get(Calendar.YEAR);
        int month = calendar.get(Calendar.MONTH);
        int day = calendar.get(Calendar.DAY_OF_MONTH);
        return year + "-" + month + "-" + day;
    }

    public void incrementReceivedLikes() {
        incrementBadgeProgress("loved", 1);
        Badge lovedBadge = getBadgeById("loved");
        if (lovedBadge != null) {
            Log.d("BadgeManager", " Loved progress updated: " + lovedBadge.getProgress() + "/" + lovedBadge.getMaxProgress());
        } else {
            Log.d("BadgeManager", " Loved badge not found or not initialized yet");
        }
    }

    public void incrementSuccessfulTrades() {
        incrementBadgeProgress("impact", 1);
        Badge impactBadge = getBadgeById("impact");
        if (impactBadge != null) {
            Log.d("BadgeManager", " Impact Maker progress updated: " + impactBadge.getProgress() + "/" + impactBadge.getMaxProgress());
        } else {
            Log.d("BadgeManager", " Impact badge not found or not initialized yet");
        }
    }

    public void checkTopUserStatus(boolean isInTop10Percent) {
        if (isInTop10Percent) {
            awardBadge("topuser");
            Log.d("BadgeManager", " Top User badge awarded!");
        }
    }

    public void awardLovedBadge(String userId) {
        db.collection("badges")
                .document(userId)
                .get()
                .addOnSuccessListener(doc -> {
                    if (doc.exists()) {
                        Map<String, Object> badgeData = (Map<String, Object>) doc.getData().get("loved");
                        if (badgeData != null) {
                            boolean isEarned = (boolean) badgeData.getOrDefault("isEarned", false);
                            if (!isEarned) {
                                Map<String, Object> update = new HashMap<>();
                                Map<String, Object> lovedBadgeData = new HashMap<>();
                                lovedBadgeData.put("title", "Loved");
                                lovedBadgeData.put("description", "Receive a 5-star review from another user.");
                                lovedBadgeData.put("isEarned", true);
                                lovedBadgeData.put("progress", 1);
                                lovedBadgeData.put("maxProgress", 1);
                                lovedBadgeData.put("category", "Community");

                                update.put("loved", lovedBadgeData);

                                db.collection("badges")
                                        .document(userId)
                                        .update(update)
                                        .addOnSuccessListener(aVoid -> {
                                            Log.d("BadgeManager", "Loved badge awarded to user: " + userId);
                                        })
                                        .addOnFailureListener(e -> {
                                            Log.e("BadgeManager", "Error awarding loved badge to user: " + userId, e);
                                        });
                            }
                        }
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e("BadgeManager", "Error checking loved badge for user: " + userId, e);
                });
    }

    private void updateCurrentUser() {
        FirebaseUser user = auth.getCurrentUser();
        if (user != null) {
            String newUserId = user.getUid();
            if (currentUserId != null && !newUserId.equals(currentUserId)) {
                Log.d("BadgeManager", "User changed from " + currentUserId + " to " + newUserId);
                currentUserId = newUserId;
            } else {
                currentUserId = newUserId;
            }
        } else {
            currentUserId = null;
        }
    }
    private void updateBadgeInFirebase(@NonNull Badge badge) {
        updateCurrentUser();

        if (currentUserId == null) return;

        Map<String, Object> badgeData = new HashMap<>();
        badgeData.put("title", badge.getTitle());
        badgeData.put("description", badge.getDescription());
        badgeData.put("isEarned", badge.isEarned());
        badgeData.put("progress", badge.getProgress());
        badgeData.put("maxProgress", badge.getMaxProgress());
        badgeData.put("category", badge.getCategory());

        Map<String, Object> update = new HashMap<>();
        update.put(badge.getId(), badgeData);

        db.collection("badges")
                .document(currentUserId)
                .set(update, SetOptions.merge())
                .addOnSuccessListener(aVoid -> {
                    Log.d("BadgeManager", "Badge " + badge.getId() + " updated in Firebase");
                })
                .addOnFailureListener(e -> {
                    Log.e("BadgeManager", "Error updating badge " + badge.getId() + " in Firebase", e);
                });
    }
}