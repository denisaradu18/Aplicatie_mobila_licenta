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

import com.example.aplicatielicenta.R;
import com.example.aplicatielicenta.models.Badge;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/**
 * Utility class to manage badge progress and state throughout the app
 */
public class BadgeManager {
    private static final String PREFS_NAME = "BadgePreferences";
    private static BadgeManager instance;
    private final SharedPreferences prefs;
    private final Context context;
    private List<Badge> badgeList;
    private static final String KEY_LAST_STREAK_DATE = "last_streak_date";


    // Interface for badge update callbacks
    public interface BadgeUpdateListener {
        void onBadgeUpdated(Badge badge, boolean newlyEarned);
    }

    private List<BadgeUpdateListener> listeners = new ArrayList<>();

    private BadgeManager(Context context) {
        this.context = context.getApplicationContext();
        this.prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        initializeBadges();
    }

    public static synchronized BadgeManager getInstance(Context context) {
        if (instance == null) {
            instance = new BadgeManager(context);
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

        // Categoria de Sustenabilitate (Sustainability)
        badgeList.add(new Badge("recycler", "Recycler",
                "Post at least 5 products to earn this badge.",
                prefs.getBoolean("badge_recycler_earned", false),
                prefs.getInt("badge_recycler_progress", 0),
                5, R.drawable.ic_badge_recycler));

        badgeList.add(new Badge("eco_hero", "Eco Hero",
                "Post 20 products to decrease waste and help the planet.",
                prefs.getBoolean("badge_eco_hero_earned", false),
                prefs.getInt("badge_eco_hero_progress", 0),
                20, R.drawable.ic_badge_recycler));

        badgeList.add(new Badge("zero_waste", "Zero Waste",
                "Post at least one product every week for a month.",
                prefs.getBoolean("badge_zero_waste_earned", false),
                prefs.getInt("badge_zero_waste_progress", 0),
                4, R.drawable.ic_badge_recycler));

        // Categoria de Comunitate (Community)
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

        badgeList.add(new Badge("trusted", "Trusted Member",
                "Receive 5 positive reviews from other users.",
                prefs.getBoolean("badge_trusted_earned", false),
                prefs.getInt("badge_trusted_progress", 0),
                5, R.drawable.ic_badge_favorite));

        badgeList.add(new Badge("community_leader", "Community Leader",
                "Get 10 likes on your posts and positive reviews.",
                prefs.getBoolean("badge_community_leader_earned", false),
                prefs.getInt("badge_community_leader_progress", 0),
                10, R.drawable.ic_badge_favorite));

        // Categoria de Activitate (Activity)
        badgeList.add(new Badge("streak", "Streak",
                "Use the app for 7 consecutive days.",
                prefs.getBoolean("badge_streak_earned", false),
                prefs.getInt("badge_streak_progress", 0),
                7, R.drawable.ic_badge_streak));

        badgeList.add(new Badge("super_streak", "Super Streak",
                "Use the app for 30 consecutive days.",
                prefs.getBoolean("badge_super_streak_earned", false),
                prefs.getInt("badge_super_streak_progress", 0),
                30, R.drawable.ic_badge_streak));

        // Categoria de Impact (Impact)
        badgeList.add(new Badge("impact", "Impact Maker",
                "Complete 10 successful transactions.",
                prefs.getBoolean("badge_impact_earned", false),
                prefs.getInt("badge_impact_progress", 0),
                10, R.drawable.ic_badge_impact));

        badgeList.add(new Badge("topuser", "Top User",
                "Be among the top 10% most active users.",
                prefs.getBoolean("badge_topuser_earned", false),
                prefs.getInt("badge_topuser_progress", 0),
                1, R.drawable.ic_badge_topuser));

        badgeList.add(new Badge("food_saver", "Food Saver",
                "Save at least 15 food items from being wasted.",
                prefs.getBoolean("badge_food_saver_earned", false),
                prefs.getInt("badge_food_saver_progress", 0),
                15, R.drawable.ic_badge_impact));

        // Categoria de Special (Special)
        badgeList.add(new Badge("early_bird", "Early Bird",
                "Be one of the first 1000 users to join the app.",
                prefs.getBoolean("badge_early_bird_earned", false),
                prefs.getInt("badge_early_bird_progress", 0),
                1, R.drawable.ic_badge_impact));
    }

    public List<Badge> getAllBadges() {
        return badgeList;
    }
    public void awardTopUserBadge(String userId) {
        FirebaseFirestore.getInstance()
                .collection("users")
                .document(userId)
                .update("topUserBadge", true)
                .addOnSuccessListener(aVoid -> Log.d("Badge", "🏅 Top User badge granted"))
                .addOnFailureListener(e -> Log.e("Badge", "❌ Failed to grant Top User badge", e));
    }

    public Badge getBadgeById(String badgeId) {
        for (Badge badge : badgeList) {
            if (badge.getId().equals(badgeId)) {
                return badge;
            }
        }
        return null;
    }

    public int getEarnedBadgesCount() {
        int count = 0;
        for (Badge badge : badgeList) {
            if (badge.isEarned()) {
                count++;
            }
        }
        return count;
    }

    /**
     * Increment a badge's progress by a specific amount
     */
    public void incrementBadgeProgress(String badgeId, int increment) {
        Badge badge = getBadgeById(badgeId);
        if (badge == null) return;

        // Skip if already earned
        if (badge.isEarned()) return;

        // Calculate new progress
        int currentProgress = badge.getProgress();
        int newProgress = Math.min(currentProgress + increment, badge.getMaxProgress());
        badge.setProgress(newProgress);

        // Check if newly earned
        boolean newlyEarned = false;
        if (newProgress >= badge.getMaxProgress() && !badge.isEarned()) {
            badge.setEarned(true);
            newlyEarned = true;
            showBadgeEarnedDialog(badge, context);
        }

        // Save to preferences
        SharedPreferences.Editor editor = prefs.edit();
        editor.putInt("badge_" + badgeId + "_progress", newProgress);
        editor.putBoolean("badge_" + badgeId + "_earned", badge.isEarned());
        editor.apply();

        // Notify listeners
        for (BadgeUpdateListener listener : listeners) {
            listener.onBadgeUpdated(badge, newlyEarned);
        }
    }

    /**
     * Set a specific progress value for a badge
     */
    public void setBadgeProgress(String badgeId, int progress) {
        Badge badge = getBadgeById(badgeId);
        if (badge == null) return;

        // Skip if already earned
        if (badge.isEarned()) return;

        // Set new progress
        int newProgress = Math.min(progress, badge.getMaxProgress());
        badge.setProgress(newProgress);

        // Check if newly earned
        boolean newlyEarned = false;
        if (newProgress >= badge.getMaxProgress() && !badge.isEarned()) {
            badge.setEarned(true);
            newlyEarned = true;
            showBadgeEarnedDialog(badge, context);
        }

        // Save to preferences
        SharedPreferences.Editor editor = prefs.edit();
        editor.putInt("badge_" + badgeId + "_progress", newProgress);
        editor.putBoolean("badge_" + badgeId + "_earned", badge.isEarned());
        editor.apply();

        // Notify listeners
        for (BadgeUpdateListener listener : listeners) {
            listener.onBadgeUpdated(badge, newlyEarned);
        }
    }

    /**
     * Directly award a badge, regardless of progress
     */
    public void awardBadge(String badgeId) {
        Badge badge = getBadgeById(badgeId);
        if (badge == null) return;

        // Skip if already earned
        if (badge.isEarned()) return;

        // Set as earned
        badge.setProgress(badge.getMaxProgress());
        badge.setEarned(true);

        // Save to preferences
        SharedPreferences.Editor editor = prefs.edit();
        editor.putInt("badge_" + badgeId + "_progress", badge.getMaxProgress());
        editor.putBoolean("badge_" + badgeId + "_earned", true);
        editor.apply();

        showBadgeEarnedDialog(badge, context);

        // Notify listeners
        for (BadgeUpdateListener listener : listeners) {
            listener.onBadgeUpdated(badge, true);
        }
    }

    /**
     * Reset all badge progress (for testing)
     */
    public void resetAllBadges() {
        SharedPreferences.Editor editor = prefs.edit();

        for (Badge badge : badgeList) {
            badge.setProgress(0);
            badge.setEarned(false);

            editor.putInt("badge_" + badge.getId() + "_progress", 0);
            editor.putBoolean("badge_" + badge.getId() + "_earned", false);
        }

        editor.apply();

        // Notify listeners
        for (Badge badge : badgeList) {
            for (BadgeUpdateListener listener : listeners) {
                listener.onBadgeUpdated(badge, false);
            }
        }
    }

    /**
     * Shows an attractive dialog when a badge is earned
     */
    public void showBadgeEarnedDialog(Badge badge, Context activityContext) {
        try {
            android.app.Dialog dialog = new android.app.Dialog(activityContext, android.R.style.Theme_Material_Light_Dialog_NoActionBar);
            dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
            dialog.setContentView(R.layout.dialog_badge_earned);
            dialog.setCancelable(false);

            // Get references to views
            ImageView badgeIcon = dialog.findViewById(R.id.iv_badge_icon);
            TextView badgeTitle = dialog.findViewById(R.id.tv_badge_title);
            TextView badgeDescription = dialog.findViewById(R.id.tv_badge_description);
            Button shareButton = dialog.findViewById(R.id.btn_share_badge);
            Button continueButton = dialog.findViewById(R.id.btn_continue);

            // Set badge details
            badgeIcon.setImageResource(badge.getIconResource());
            badgeTitle.setText(badge.getTitle());
            badgeDescription.setText(badge.getDescription());

            // Set up button listeners
            shareButton.setOnClickListener(v -> {
                // Implementare share
                String shareText = "I just earned the " + badge.getTitle() + " badge in FoodShare App! " +
                        badge.getDescription() + " #FoodShare #ReduceWaste";

                android.content.Intent shareIntent = new android.content.Intent(android.content.Intent.ACTION_SEND);
                shareIntent.setType("text/plain");
                shareIntent.putExtra(android.content.Intent.EXTRA_SUBJECT, "New Badge Earned!");
                shareIntent.putExtra(android.content.Intent.EXTRA_TEXT, shareText);
                activityContext.startActivity(android.content.Intent.createChooser(shareIntent, "Share badge via"));
            });

            continueButton.setOnClickListener(v -> dialog.dismiss());

            // Show dialog
            dialog.show();

            // Animate badge icon
            Animation pulseAnimation = AnimationUtils.loadAnimation(activityContext, R.anim.pulse_animation);
            badgeIcon.startAnimation(pulseAnimation);

        } catch (Exception e) {
            // Fallback to toast if anything goes wrong
            Toast.makeText(context,
                    "Congratulations! You earned the " + badge.getTitle() + " badge!",
                    Toast.LENGTH_LONG).show();
            Log.e("BadgeManager", "Error showing earned badge dialog", e);
        }
    }

    /**
     * Helper methods for specific badge types
     */
    public void incrementRecycledItems() {
        incrementBadgeProgress("recycler", 1); // rămâne la fel
    }


    public void incrementSharedPosts() {

        incrementBadgeProgress("sharer", 1); // OK, doar că se va apela din logica de tranzacții complete, nu postare
    }


    public void incrementDailyStreak() {
        // Verificăm data ultimei incrementări
        String lastDate = prefs.getString(KEY_LAST_STREAK_DATE, "");
        String today = getTodayDateString();

        if (today.equals(lastDate)) {
            // Deja incrementat azi, nu mai facem nimic
            Log.d("BadgeManager", "✅ Streak deja actualizat azi");
            return;
        }

        // Dacă ziua e diferită => incrementăm streak
        incrementBadgeProgress("streak", 1);

        // Salvăm data curentă ca ultima zi de incrementare
        prefs.edit().putString(KEY_LAST_STREAK_DATE, today).apply();
    }
    private String getTodayDateString() {
        Calendar calendar = Calendar.getInstance();
        int year = calendar.get(Calendar.YEAR);
        int month = calendar.get(Calendar.MONTH); // 0-based
        int day = calendar.get(Calendar.DAY_OF_MONTH);
        return year + "-" + month + "-" + day;
    }


    public void incrementReceivedLikes() {

        incrementBadgeProgress("loved", 1);
    }

    public void incrementSuccessfulTrades() {
        incrementBadgeProgress("impact", 1);
    }

    /**
     * Helper methods for new badge types
     */
    public void incrementEcoHero() {
        incrementBadgeProgress("eco_hero", 1);
        // Folosim același eveniment pentru a incrementa și badge-ul recycler
        incrementRecycledItems();
    }

    public void incrementZeroWaste() {
        incrementBadgeProgress("zero_waste", 1);
    }

    public void incrementTrustedMember() {
        incrementBadgeProgress("trusted", 1);
    }

    public void incrementCommunityLeader() {
        incrementBadgeProgress("community_leader", 1);
    }

    public void incrementSuperStreak() {
        incrementBadgeProgress("super_streak", 1);
        // Folosim același eveniment pentru a incrementa și badge-ul streak normal
        incrementDailyStreak();
    }

    public void incrementFoodSaver() {
        incrementBadgeProgress("food_saver", 1);
    }

    public void checkForEarlyBird(int userRegistrationRank) {
        if (userRegistrationRank <= 1000) {
            awardBadge("early_bird");
        }
    }


    public void checkTopUserStatus(boolean isInTop10Percent) {
        if (isInTop10Percent) {
            awardBadge("topuser");
        }
    }
}