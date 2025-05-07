package com.example.aplicatielicenta.admin;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.MenuInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.example.aplicatielicenta.R;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class AdminPostAdapter extends RecyclerView.Adapter<AdminPostAdapter.PostViewHolder> {

    public interface OnPostActionListener {
        void onPostAction(String action, AdminPostModel post);
    }

    private final List<AdminPostModel> postList;
    private final Context context;
    private final OnPostActionListener listener;

    public AdminPostAdapter(List<AdminPostModel> postList, Context context, OnPostActionListener listener) {
        this.postList = postList;
        this.context = context;
        this.listener = listener;
    }

    public void updateList(List<AdminPostModel> updatedList) {
        postList.clear();
        postList.addAll(updatedList);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public PostViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_admin_post, parent, false);
        return new PostViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull PostViewHolder holder, int position) {
        AdminPostModel post = postList.get(position);

        holder.title.setText(post.getTitle());
        holder.userName.setText(post.getUserName());
        holder.date.setText(formatDate(post.getCreatedAt()));
        holder.status.setText(post.isActive() ? "Active" : "Inactive");
        holder.reports.setText("Reports: " + post.getReportsCount());

        Glide.with(context)
                .load(post.getImageUrl())
                .placeholder(R.drawable.placeholder_image)
                .into(holder.image);

        holder.btnMore.setOnClickListener(v -> showPopupMenu(holder.btnMore, post));
    }

    private void showPopupMenu(View view, AdminPostModel post) {
        PopupMenu popup = new PopupMenu(context, view);
        MenuInflater inflater = popup.getMenuInflater();
        inflater.inflate(R.menu.menu_admin_post, popup.getMenu());

        popup.setOnMenuItemClickListener(item -> {
            int id = item.getItemId();
            if (id == R.id.action_view) {
                listener.onPostAction("view", post);
            } else if (id == R.id.action_toggle_status) {
                listener.onPostAction("toggle", post);
            } else if (id == R.id.action_delete) {
                listener.onPostAction("delete", post);
            } else if (id == R.id.action_reports) {
                listener.onPostAction("reports", post);
            }
            return true;
        });
        popup.show();
    }

    private String formatDate(Date date) {
        SimpleDateFormat sdf = new SimpleDateFormat("dd MMM yyyy", Locale.getDefault());
        return sdf.format(date);
    }

    @Override
    public int getItemCount() {
        return postList.size();
    }

    public static class PostViewHolder extends RecyclerView.ViewHolder {
        TextView title, userName, date, status, reports;
        ImageView image;
        ImageButton btnMore;

        public PostViewHolder(@NonNull View itemView) {
            super(itemView);
            title = itemView.findViewById(R.id.text_post_title);
            userName = itemView.findViewById(R.id.text_post_user);
            date = itemView.findViewById(R.id.text_post_date);
            status = itemView.findViewById(R.id.text_post_status);
            reports = itemView.findViewById(R.id.text_post_reports);
            image = itemView.findViewById(R.id.image_post);
            btnMore = itemView.findViewById(R.id.btn_post_more);
        }
    }
}
