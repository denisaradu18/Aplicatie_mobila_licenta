package com.example.aplicatielicenta.adapters;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.example.aplicatielicenta.R;
import com.example.aplicatielicenta.models.Badge;

import java.util.List;

public class BadgeAdapter extends RecyclerView.Adapter<BadgeAdapter.BadgeViewHolder> {

    private List<Badge> badges;
    private Context context;
    private OnBadgeClickListener onBadgeClickListener;

    public interface OnBadgeClickListener {
        void onBadgeClick(Badge badge);
    }

    public BadgeAdapter(Context context, List<Badge> badges, OnBadgeClickListener listener) {
        this.context = context;
        this.badges = badges;
        this.onBadgeClickListener = listener;
    }

    @NonNull
    @Override
    public BadgeViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_badge, parent, false);
        return new BadgeViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull BadgeViewHolder holder, int position) {
        Badge badge = badges.get(position);

        holder.tvBadgeTitle.setText(badge.getTitle());
        holder.tvBadgeDescription.setText(badge.getDescription());
        holder.ivBadgeIcon.setImageResource(badge.getIconResource());

        if (badge.isEarned()) {
            holder.flBadgeBackground.setBackgroundResource(R.drawable.bg_badge_earned);
            holder.ivBadgeIcon.setAlpha(1.0f);
            holder.ivLock.setVisibility(View.GONE);
            holder.tvStatus.setText("Earned");
            holder.tvStatus.setBackgroundResource(R.drawable.bg_badge_earned_label);
            holder.tvStatus.setTextColor(ContextCompat.getColor(context, R.color.green));

            holder.progressContainer.setVisibility(View.GONE);
            holder.tvStatus.setVisibility(View.VISIBLE);
        } else {
            holder.flBadgeBackground.setBackgroundResource(R.drawable.bg_badge_locked);
            holder.ivBadgeIcon.setAlpha(0.5f);
            holder.ivLock.setVisibility(View.VISIBLE);
            holder.progressContainer.setVisibility(View.VISIBLE);

            holder.pbBadgeProgress.setIndeterminate(false);
            holder.pbBadgeProgress.setProgress(badge.getProgressPercent());

            String progressUnit = "";
            switch (badge.getId()) {
                case "recycler":
                    progressUnit = " products posted";
                    break;
                case "sharer":
                    progressUnit = " successful transactions";
                    break;
                case "streak":
                    progressUnit = " consecutive days";
                    break;
                case "loved":
                    progressUnit = " 5-star review";
                    if (badge.getMaxProgress() > 1) progressUnit += "s";
                    break;
                case "impact":
                    progressUnit = " successful transactions";
                    break;
                case "topuser":
                    progressUnit = " (top 10% active users)";
                    break;
                default:
                    progressUnit = " progress";
            }

            holder.tvProgressText.setTextSize(14);
            holder.tvProgressText.setText("Your progress: " + badge.getProgress() + "/" + badge.getMaxProgress() + progressUnit);
            holder.tvStatus.setVisibility(View.GONE);
        }

        holder.itemView.setOnClickListener(v -> {
            if (onBadgeClickListener != null) {
                onBadgeClickListener.onBadgeClick(badge);
            }
        });
    }

    @Override
    public int getItemCount() {
        return badges != null ? badges.size() : 0;
    }

    public void updateBadges(List<Badge> newBadges) {
        this.badges = newBadges;
        notifyDataSetChanged();
    }

    static class BadgeViewHolder extends RecyclerView.ViewHolder {
        FrameLayout flBadgeBackground;
        ImageView ivBadgeIcon, ivLock;
        TextView tvBadgeTitle, tvBadgeDescription, tvStatus, tvProgressText;
        ProgressBar pbBadgeProgress;
        View progressContainer;

        public BadgeViewHolder(@NonNull View itemView) {
            super(itemView);
            flBadgeBackground = itemView.findViewById(R.id.fl_badge_background);
            ivBadgeIcon = itemView.findViewById(R.id.iv_badge_icon);
            ivLock = itemView.findViewById(R.id.iv_badge_lock);
            tvBadgeTitle = itemView.findViewById(R.id.tv_badge_title);
            tvBadgeDescription = itemView.findViewById(R.id.tv_badge_description);
            tvStatus = itemView.findViewById(R.id.tv_badge_status);
            pbBadgeProgress = itemView.findViewById(R.id.pb_badge_progress);
            tvProgressText = itemView.findViewById(R.id.tv_progress_text);
            progressContainer = itemView.findViewById(R.id.progress_container);
        }
    }
}