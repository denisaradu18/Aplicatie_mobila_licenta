package com.example.aplicatielicenta.adapters;

import android.content.Context;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.aplicatielicenta.R;
import com.example.aplicatielicenta.models.MessageModel;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class ChatAdapter extends RecyclerView.Adapter<ChatAdapter.ChatViewHolder> {
    private final Context context;
    private List<MessageModel> messageList;
    private final String currentUserId;
    private static final int VIEW_TYPE_SENT = 1;
    private static final int VIEW_TYPE_RECEIVED = 0;
    private static final int VIEW_TYPE_SYSTEM = 2;

    public ChatAdapter(Context context, List<MessageModel> messageList, String currentUserId) {
        this.context = context;
        this.messageList = messageList;
        this.currentUserId = currentUserId;
    }

    @NonNull
    @Override
    public ChatViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view;
        if (viewType == VIEW_TYPE_SYSTEM) {
            view = LayoutInflater.from(context).inflate(R.layout.item_message_system, parent, false);
        } else if (viewType == VIEW_TYPE_SENT) {
            view = LayoutInflater.from(context).inflate(R.layout.item_message_sent, parent, false);
        } else {
            view = LayoutInflater.from(context).inflate(R.layout.item_message_received, parent, false);
        }
        return new ChatViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ChatViewHolder holder, int position) {
        MessageModel message = messageList.get(position);

        if (message == null || message.getMessage() == null) {
            Log.e("ChatAdapter", "⚠️ messageText este null!");
            return;
        }

        holder.messageText.setText(message.getMessage());
        int viewType = getItemViewType(position);
        if (viewType == VIEW_TYPE_SYSTEM) {
            if (holder.messageTime != null) holder.messageTime.setVisibility(View.GONE);
            if (holder.messageStatus != null) holder.messageStatus.setVisibility(View.GONE);
            holder.itemView.clearAnimation();
            return;
        }

        SimpleDateFormat sdf = new SimpleDateFormat("HH:mm", Locale.getDefault());
        String time = sdf.format(new Date(message.getTimestamp()));
        if (holder.messageTime != null) {
            holder.messageTime.setText(time);
        }

        if (holder.messageStatus != null && viewType == VIEW_TYPE_SENT) {
            if (message.isRead()) {
                holder.messageStatus.setText("Seen");
            } else if (message.isDelivered()) {
                holder.messageStatus.setText("Delivered");
            } else {
                holder.messageStatus.setText("Sent");
            }
        }
        if (position > messageList.size() - 2) {
            Animation animation = AnimationUtils.loadAnimation(holder.itemView.getContext(), R.anim.chat_fade_in);
            holder.itemView.startAnimation(animation);
        } else {
            holder.itemView.clearAnimation();
        }
    }

    @Override
    public int getItemViewType(int position) {
        MessageModel message = messageList.get(position);
        if ("system".equals(message.getSenderId())) {
            return VIEW_TYPE_SYSTEM;
        }
        return message.getSenderId().equals(currentUserId) ? VIEW_TYPE_SENT : VIEW_TYPE_RECEIVED;
    }

    @Override
    public int getItemCount() {
        return messageList != null ? messageList.size() : 0;
    }

    public void updateMessages(List<MessageModel> newMessages) {
        this.messageList = newMessages;
        notifyDataSetChanged();
    }

    public void updateMessagesWithDiffUtil(List<MessageModel> newMessages) {
        if (this.messageList == null) {
            this.messageList = newMessages;
            notifyItemRangeInserted(0, newMessages.size());
            return;
        }

        if (newMessages.size() > this.messageList.size()) {
            int newItemsCount = newMessages.size() - this.messageList.size();
            this.messageList = newMessages;
            notifyItemRangeInserted(this.messageList.size() - newItemsCount, newItemsCount);
        } else {
            this.messageList = newMessages;
            notifyDataSetChanged();
        }
    }

    public static class ChatViewHolder extends RecyclerView.ViewHolder {
        TextView messageText;
        TextView messageTime;
        TextView messageStatus;

        public ChatViewHolder(@NonNull View itemView) {
            super(itemView);
            messageText = itemView.findViewById(R.id.messageText);
            messageTime = itemView.findViewById(R.id.messageTime);
            messageStatus = itemView.findViewById(R.id.messageStatus);
        }
    }
}
