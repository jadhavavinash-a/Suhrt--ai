package com.suhrtai;

import android.util.Log;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.io.IOException;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

// Handles all communication with the Google Gemini API
public class GeminiApiClient {

    private static final String TAG       = "GeminiApiClient";
    private static final String API_KEY   = "AIzaSyCpF7Bth67kibKh-JH3fHbVyn6YeJ8s7Ds";
    private static final String MODEL     = "gemini-2.0-flash";
    private static final String ENDPOINT  =
            "https://generativelanguage.googleapis.com/v1beta/models/"
            + MODEL + ":generateContent?key=" + API_KEY;

    private static final String SYSTEM_INSTRUCTION =
            "You are Suhrt AI, an advanced personal smartphone assistant. " +
            "You support English, Hindi, and Telugu languages. " +
            "Reply in the same language the user speaks. " +
            "You are helpful, intelligent, proactive, and security-focused. " +
            "For travel queries: give complete plan with transport options, hotels, budget. " +
            "For security queries: explain clearly and give actionable advice. " +
            "For content creation: generate posts, captions, hashtags, meme ideas. " +
            "Keep responses concise unless asked for detail.";

    private final OkHttpClient httpClient = new OkHttpClient();
    private final JSONArray    chatHistory = new JSONArray();

    public interface ResponseCallback {
        void onSuccess(String response);
        void onError(String error);
    }

    // Send a message and get AI response asynchronously
    public void sendMessage(String userMessage, ResponseCallback callback) {
        try {
            // Add user message to history
            JSONObject userTurn = new JSONObject();
            userTurn.put("role", "user");
            JSONArray userParts = new JSONArray();
            JSONObject userPart = new JSONObject();
            userPart.put("text", userMessage);
            userParts.put(userPart);
            userTurn.put("parts", userParts);
            chatHistory.put(userTurn);

            // Build request body
            JSONObject body = new JSONObject();

            // System instruction
            JSONObject sysInstruction = new JSONObject();
            JSONArray sysParts = new JSONArray();
            JSONObject sysPart = new JSONObject();
            sysPart.put("text", SYSTEM_INSTRUCTION);
            sysParts.put(sysPart);
            sysInstruction.put("parts", sysParts);
            body.put("system_instruction", sysInstruction);

            // Chat history
            body.put("contents", chatHistory);

            // Generation config
            JSONObject genConfig = new JSONObject();
            genConfig.put("maxOutputTokens", 800);
            genConfig.put("temperature", 0.7);
            body.put("generationConfig", genConfig);

            RequestBody requestBody = RequestBody.create(
                    body.toString(),
                    MediaType.parse("application/json; charset=utf-8")
            );

            Request request = new Request.Builder()
                    .url(ENDPOINT)
                    .post(requestBody)
                    .addHeader("Content-Type", "application/json")
                    .build();

            httpClient.newCall(request).enqueue(new Callback() {
                @Override
                public void onFailure(okhttp3.Call call, IOException e) {
                    callback.onError("Network error: " + e.getMessage());
                }

                @Override
                public void onResponse(okhttp3.Call call, Response response) throws IOException {
                    if (!response.isSuccessful()) {
                        callback.onError("API error: " + response.code() + " " + response.message());
                        return;
                    }
                    try {
                        String responseBody = response.body().string();
                        JSONObject json     = new JSONObject(responseBody);
                        String answer = json
                                .getJSONArray("candidates")
                                .getJSONObject(0)
                                .getJSONObject("content")
                                .getJSONArray("parts")
                                .getJSONObject(0)
                                .getString("text");

                        // Add model reply to history
                        JSONObject modelTurn = new JSONObject();
                        modelTurn.put("role", "model");
                        JSONArray modelParts = new JSONArray();
                        JSONObject modelPart = new JSONObject();
                        modelPart.put("text", answer);
                        modelParts.put(modelPart);
                        modelTurn.put("parts", modelParts);
                        chatHistory.put(modelTurn);

                        callback.onSuccess(answer);
                    } catch (JSONException e) {
                        callback.onError("Parse error: " + e.getMessage());
                    }
                }
            });

        } catch (JSONException e) {
            callback.onError("Request build error: " + e.getMessage());
        }
    }
}
