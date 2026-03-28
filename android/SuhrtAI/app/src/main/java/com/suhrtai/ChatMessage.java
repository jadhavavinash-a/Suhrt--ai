package com.suhrtai;

// Model class for a single chat message
public class ChatMessage {

    public static final int TYPE_USER = 0;
    public static final int TYPE_BOT  = 1;

    private String text;
    private int    type;  // TYPE_USER or TYPE_BOT

    public ChatMessage(String text, int type) {
        this.text = text;
        this.type = type;
    }

    public String getText() { return text; }
    public int    getType() { return type; }
}
