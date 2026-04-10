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
import androidx.recyclerview.widget.RecyclerView;

import com.example.aplicatielicenta.R;
import com.example.aplicatielicenta.adapters.BadgeAdapter;
import com.example.aplicatielicenta.models.Badge;
import com.example.aplicatielicenta.models.BadgeManager;

import java.util.List;

public class BadgesActivity extends AppCompatActivity implements BadgeAdapter.OnBadgeClickListener {

    private RecyclerView recyclerViewBadges;
    private BadgeAdapter badgeAdapter;
    private List<Badge> badgeList;
    private ProgressBar progressBarBadges;
    private TextView tvBadgeCount;
    String instruction;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_badges);

        recyclerViewBadges = findViewById(R.id.recyclerViewBadges);
        progressBarBadges = findViewById(R.id.badgeProgressBar);
        tvBadgeCount = findViewById(R.id.badgeCountText);

        GridLayoutManager gridLayoutManager = new GridLayoutManager(this, 2);
        recyclerViewBadges.setLayoutManager(gridLayoutManager);

        initializeBadges();

        badgeAdapter = new BadgeAdapter(this, badgeList, this);
        recyclerViewBadges.setAdapter(badgeAdapter);

        updateBadgeProgress();
    }

    private void initializeBadges() {
        badgeList = BadgeManager.getInstance(this).getAllBadges();
    }

    private void updateBadgeProgress() {
        int earnedBadges = BadgeManager.getInstance(this).getEarnedBadgesCount();
        int totalBadges = badgeList.size();
        int progressPercentage = (totalBadges > 0) ? (earnedBadges * 100 / totalBadges) : 0;

        progressBarBadges.setIndeterminate(false);
        progressBarBadges.setProgress(progressPercentage);

        tvBadgeCount.setText(earnedBadges + "/" + totalBadges + " badges earned");

        TextView titleText = findViewById(R.id.titleTextView);
        titleText.setText("Achievements (" + earnedBadges + "/" + totalBadges + ")");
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

        ImageView ivBadgeIcon = dialog.findViewById(R.id.iv_badge_icon);
        TextView tvBadgeTitle = dialog.findViewById(R.id.tv_badge_title);
        TextView tvBadgeDescription = dialog.findViewById(R.id.tv_badge_description);
        TextView tvStatus = dialog.findViewById(R.id.tv_badge_status);
        View progressContainer = dialog.findViewById(R.id.progress_container);
        ProgressBar pbBadgeProgress = dialog.findViewById(R.id.pb_badge_progress);
        TextView tvProgressText = dialog.findViewById(R.id.tv_progress_text);
        TextView tvEarnInstructions = dialog.findViewById(R.id.tv_earn_instructions);
        Button btnClose = dialog.findViewById(R.id.btn_close_dialog);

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
                instruction = badge.getDescription();
        }
        tvBadgeDescription.setText(instruction);

        if (badge.isEarned()) {
            tvStatus.setVisibility(View.VISIBLE);
            progressContainer.setVisibility(View.GONE);
            tvStatus.setText("Earned");
            tvEarnInstructions.setText("Congratulations! You've earned this badge.");
        } else {
            tvStatus.setVisibility(View.GONE);
            progressContainer.setVisibility(View.VISIBLE);
            pbBadgeProgress.setIndeterminate(false);
            pbBadgeProgress.setProgress(badge.getProgressPercent());

            String progressText = "";
            String remainingText = "";
            int remaining = badge.getMaxProgress() - badge.getProgress();

            switch (badge.getId()) {
                case "recycler":
                    progressText = "You have posted " + badge.getProgress() + " out of " + badge.getMaxProgress() + " products";
                    remainingText = "Post " + remaining + " more product" + (remaining != 1 ? "s" : "") + " to earn this badge!";
                    break;
                case "sharer":
                    progressText = "You have completed " + badge.getProgress() + " out of " + badge.getMaxProgress() + " transactions";
                    remainingText = "Complete " + remaining + " more transaction" + (remaining != 1 ? "s" : "") + " to earn this badge!";
                    break;
                case "streak":
                    progressText = "You've used the app for " + badge.getProgress() + " out of " + badge.getMaxProgress() + " consecutive days";
                    remainingText = "Keep using the app for " + remaining + " more day" + (remaining != 1 ? "s" : "") + " to earn this badge!";
                    break;
                case "loved":
                    progressText = "You've received " + badge.getProgress() + " out of " + badge.getMaxProgress() + " 5-star reviews";
                    remainingText = "Get " + remaining + " more 5-star review" + (remaining != 1 ? "s" : "") + " to earn this badge!";
                    break;
                case "impact":
                    progressText = "You've completed " + badge.getProgress() + " out of " + badge.getMaxProgress() + " successful transactions";
                    remainingText = "Complete " + remaining + " more transaction" + (remaining != 1 ? "s" : "") + " to earn this badge!";
                    break;
                case "topuser":
                    progressText = "Become one of the top 10% most active users";
                    remainingText = "Keep being active on the platform to reach the top 10%!";
                    break;
                default:
                    progressText = "Your progress: " + badge.getProgress() + "/" + badge.getMaxProgress();
                    remainingText = "Continue participating to earn this badge!";
            }

            tvEarnInstructions.setText(progressText + "\n\n" + remainingText);
            tvEarnInstructions.setTextSize(14);
        }

        btnClose.setOnClickListener(v -> dialog.dismiss());

        dialog.show();
    }

    public void updateBadgeProgress(String badgeId, int progress) {
        for (Badge badge : badgeList) {
            if (badge.getId().equals(badgeId)) {
                badge.setProgress(progress);

                if (progress >= badge.getMaxProgress() && !badge.isEarned()) {
                    badge.setEarned(true);
                }

                badgeAdapter.notifyDataSetChanged();
                updateBadgeProgress();
                break;
            }
        }
    }
}