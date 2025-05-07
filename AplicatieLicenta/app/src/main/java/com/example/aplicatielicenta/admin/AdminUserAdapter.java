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
import com.google.android.material.chip.Chip;

import java.util.List;

public class AdminUserAdapter extends RecyclerView.Adapter<AdminUserAdapter.UserViewHolder> {

    private List<AdminUserModel> users;
    private final Context context;
    private final OnUserActionListener listener;

    public interface OnUserActionListener {
        void onUserAction(String action, AdminUserModel user);
    }

    public AdminUserAdapter(Context context, List<AdminUserModel> users, OnUserActionListener listener) {
        this.context = context;
        this.users = users;
        this.listener = listener;
    }

    public void updateList(List<AdminUserModel> newList) {
        this.users = newList;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public UserViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_admin_user, parent, false);
        return new UserViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull UserViewHolder holder, int position) {
        AdminUserModel user = users.get(position);

        holder.name.setText(user.getName());
        holder.email.setText(user.getEmail());
        holder.role.setText(user.isAdmin() ? "Admin" : "User");
        holder.status.setText(user.isBanned() ? "Banned" : "Active");
        holder.status.setChipBackgroundColorResource(user.isBanned() ? R.color.red : R.color.green);

        Glide.with(context)
                .load(user.getProfileImageUrl())
                .placeholder(R.drawable.ic_user_avatar)
                .circleCrop()
                .into(holder.profileImage);

        holder.btnMore.setOnClickListener(view -> showPopupMenu(view, user));
    }

    private void showPopupMenu(View view, AdminUserModel user) {
        PopupMenu popup = new PopupMenu(view.getContext(), view);

        MenuInflater inflater = popup.getMenuInflater();
        inflater.inflate(R.menu.menu_admin_user, popup.getMenu());

        popup.setOnMenuItemClickListener(item -> {
            int itemId = item.getItemId();
            if (itemId == R.id.action_ban) {
                listener.onUserAction("ban", user);
                return true;
            } else if (itemId == R.id.action_admin) {
                listener.onUserAction("admin", user);
                return true;
            } else if (itemId == R.id.action_delete) {
                listener.onUserAction("delete", user);
                return true;
            } else if (itemId == R.id.action_view) {
                listener.onUserAction("view", user);
                return true;
            }
            return false;
        });
        popup.show();
    }

    @Override
    public int getItemCount() {
        return users.size();
    }

    public static class UserViewHolder extends RecyclerView.ViewHolder {
        TextView name, email;
        Chip role, status;
        ImageView profileImage;
        ImageButton btnMore;

        public UserViewHolder(@NonNull View itemView) {
            super(itemView);
            name = itemView.findViewById(R.id.text_name);
            email = itemView.findViewById(R.id.text_email);
            role = itemView.findViewById(R.id.text_role);
            status = itemView.findViewById(R.id.text_status);
            profileImage = itemView.findViewById(R.id.image_profile);
            btnMore = itemView.findViewById(R.id.btn_more);
        }
    }
}
