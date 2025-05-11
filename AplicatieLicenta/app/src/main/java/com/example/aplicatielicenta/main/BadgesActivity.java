package com.example.aplicatielicenta.main;

import android.app.Dialog;
import android.os.Bundle;
import android.view.View;
import android.view.Window;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.aplicatielicenta.R;
import com.example.aplicatielicenta.adapters.BadgeAdapter;
import com.example.aplicatielicenta.adapters.BadgeCategoryAdapter;
import com.example.aplicatielicenta.models.Badge;
import com.example.aplicatielicenta.models.BadgeManager;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class BadgesActivity extends AppCompatActivity implements BadgeAdapter.OnBadgeClickListener {

    private RecyclerView recyclerViewBadges;
    private BadgeCategoryAdapter categoryAdapter;
    private List<Badge> badgeList;
    private ProgressBar progressBarBadges;
    private TextView tvBadgeCount;
    String instruction;
    private Map<String, List<Badge>> badgesByCategory;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_badges);

        // Initialize views
        recyclerViewBadges = findViewById(R.id.recyclerViewBadges);
        progressBarBadges = findViewById(R.id.badgeProgressBar);
        tvBadgeCount = findViewById(R.id.badgeCountText);

        // Setup RecyclerView
        recyclerViewBadges.setLayoutManager(new LinearLayoutManager(this));

        // Initialize badge list and group by category
        initializeBadges();
        groupBadgesByCategory();

        // Create and set adapter
        categoryAdapter = new BadgeCategoryAdapter(this, badgesByCategory, this);
        recyclerViewBadges.setAdapter(categoryAdapter);

        // Update badge progress
        updateBadgeProgress();
    }

    private void initializeBadges() {
        badgeList = BadgeManager.getInstance(this).getAllBadges();
    }

    private void groupBadgesByCategory() {
        badgesByCategory = new HashMap<>();

        for (Badge badge : badgeList) {
            String category = badge.getCategory();
            if (!badgesByCategory.containsKey(category)) {
                badgesByCategory.put(category, new ArrayList<>());
            }
            badgesByCategory.get(category).add(badge);
        }
    }

    private void updateBadgeProgress() {
        int earnedBadges = BadgeManager.getInstance(this).getEarnedBadgesCount();
        int totalBadges = badgeList.size();
        int progressPercentage = (totalBadges > 0) ? (earnedBadges * 100 / totalBadges) : 0;

        progressBarBadges.setProgress(progressPercentage);
        tvBadgeCount.setText(earnedBadges + "/" + totalBadges + " badges");
    }

    @Override
    public void onBadgeClick(Badge badge) {
        showBadgeDetailDialog(badge);
    }

    private void showBadgeDetailDialog(Badge badge) {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.dialog_badge_details);
        dialog.setCancelable(true);

        // Initialize dialog views
        ImageView ivBadgeIcon = dialog.findViewById(R.id.iv_badge_icon);
        TextView tvBadgeTitle = dialog.findViewById(R.id.tv_badge_title);
        TextView tvBadgeDescription = dialog.findViewById(R.id.tv_badge_description);
        TextView tvStatus = dialog.findViewById(R.id.tv_badge_status);
        View progressContainer = dialog.findViewById(R.id.progress_container);
        ProgressBar pbBadgeProgress = dialog.findViewById(R.id.pb_badge_progress);
        TextView tvProgressText = dialog.findViewById(R.id.tv_progress_text);
        TextView tvEarnInstructions = dialog.findViewById(R.id.tv_earn_instructions);
        Button btnClose = dialog.findViewById(R.id.btn_close_dialog);

        // Set badge icon and details
        ivBadgeIcon.setImageResource(badge.getIconResource());
        tvBadgeTitle.setText(badge.getTitle());
        switch (badge.getId()) {
            case "recycler":
                instruction = "Post at least 5 products to earn this badge.";
                break;
            case "sharer":
                instruction = "Complete 5 successful transactions to earn this badge.";
                break;
            case "topuser":
                instruction = "Be among the top 10% most active users.";
                break;
            case "streak":
                instruction = "Use the app for 7 consecutive days.";
                break;
            case "loved":
                instruction = "Receive a 5-star review from another user.";
                break;
            case "impact":
                instruction = "Complete 10 successful transactions.";
                break;
            default:
                instruction = badge.getDescription(); // fallback
        }
        tvBadgeDescription.setText(instruction);

        // Configure status and progress based on earned status
        if (badge.isEarned()) {
            tvStatus.setVisibility(View.VISIBLE);
            progressContainer.setVisibility(View.GONE);
            tvStatus.setText("Earned");
            tvEarnInstructions.setText("Congratulations! You've earned this badge.");
        } else {
            tvStatus.setVisibility(View.GONE);
            progressContainer.setVisibility(View.VISIBLE);
            pbBadgeProgress.setProgress(badge.getProgressPercent());

            // Set progress text based on badge type
            String progressUnit = "";
            switch (badge.getId()) {
                case "recycler":
                    progressUnit = " items";
                    break;
                case "sharer":
                    progressUnit = " posts";
                    break;
                case "streak":
                    progressUnit = " days";
                    break;
                case "loved":
                    progressUnit = " likes";
                    break;
                case "impact":
                    progressUnit = " trades";
                    break;
                default:
                    progressUnit = "";
            }

            tvProgressText.setText(badge.getProgress() + "/" + badge.getMaxProgress() + progressUnit);

            // Set instructions on how to earn
            tvEarnInstructions.setText("Continue " +
                    (badge.getId().equals("recycler") ? "recycling items" :
                            badge.getId().equals("sharer") ? "sharing posts" :
                                    badge.getId().equals("streak") ? "being active daily" :
                                            badge.getId().equals("loved") ? "creating engaging content to get likes" :
                                                    badge.getId().equals("impact") ? "making successful trades" :
                                                            "participating in the community") +
                    " to earn this badge!");
        }

        // Set close button click listener
        btnClose.setOnClickListener(v -> dialog.dismiss());

        // Show dialog
        dialog.show();
    }

    // Method to update badge progress - could be called from other parts of the app
    public void updateBadgeProgress(String badgeId, int progress) {
        for (Badge badge : badgeList) {
            if (badge.getId().equals(badgeId)) {
                badge.setProgress(progress);

                // Check if badge should be marked as earned
                if (progress >= badge.getMaxProgress() && !badge.isEarned()) {
                    badge.setEarned(true);
                    // You could add some celebration animation or notification here
                }

                // Update UI
                categoryAdapter.updateData();
                updateBadgeProgress();
                break;
            }
        }
    }
}