package com.suhrtai;

import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import java.util.List;

public class ChatAdapter extends RecyclerView.Adapter<ChatAdapter.ChatViewHolder> {

    private List<ChatMessage> messages;

    public ChatAdapter(List<ChatMessage> messages) {
        this.messages = messages;
    }

    @NonNull
    @Override
    public ChatViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_message, parent, false);
        return new ChatViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ChatViewHolder holder, int position) {
        ChatMessage msg = messages.get(position);
        holder.textMessage.setText(msg.getText());

        LinearLayout.LayoutParams params =
                (LinearLayout.LayoutParams) holder.textMessage.getLayoutParams();

        if (msg.getType() == ChatMessage.TYPE_USER) {
            // User message: right-aligned, blue background
            holder.textMessage.setBackgroundResource(R.drawable.bg_user_bubble);
            holder.container.setGravity(Gravity.END);
            params.setMargins(120, 8, 16, 8);
        } else {
            // Bot message: left-aligned, dark background
            holder.textMessage.setBackgroundResource(R.drawable.bg_bot_bubble);
            holder.container.setGravity(Gravity.START);
            params.setMargins(16, 8, 120, 8);
        }
        holder.textMessage.setLayoutParams(params);
    }

    @Override
    public int getItemCount() {
        return messages.size();
    }

    static class ChatViewHolder extends RecyclerView.ViewHolder {
        TextView      textMessage;
        LinearLayout  container;

        ChatViewHolder(View itemView) {
            super(itemView);
            textMessage = itemView.findViewById(R.id.textMessage);
            container   = itemView.findViewById(R.id.messageContainer);
        }
    }
}
