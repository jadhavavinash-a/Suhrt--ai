package com.suhrtai;

import android.Manifest;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {

    // UI elements
    private RecyclerView    recyclerView;
    private ChatAdapter     chatAdapter;
    private List<ChatMessage> messages = new ArrayList<>();
    private EditText        inputField;
    private ImageButton     sendButton;
    private ImageButton     voiceButton;
    private TextView        statusText;

    // Core components
    private GeminiApiClient geminiClient;
    private TextToSpeech    tts;
    private SpeechRecognizer speechRecognizer;
    private Handler         mainHandler = new Handler(Looper.getMainLooper());

    // User profile
    private SharedPreferences prefs;
    private static final String PREFS_NAME = "SuhrtAIPrefs";

    // Voice language (default: English India)
    private String voiceLang = "en-IN";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        prefs       = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        geminiClient = new GeminiApiClient();

        initViews();
        initTTS();
        initSpeechRecognizer();
        requestPermissions();

        // Welcome message
        String name = prefs.getString("user_name", "");
        String greeting = name.isEmpty()
                ? "Hello! I am Suhrt AI. Type or speak to get started!"
                : "Welcome back " + name + "! How can I help you today?";
        addBotMessage(greeting);
    }

    // ── UI Setup ──────────────────────────────────────────────
    private void initViews() {
        recyclerView = findViewById(R.id.recyclerView);
        inputField   = findViewById(R.id.inputField);
        sendButton   = findViewById(R.id.sendButton);
        voiceButton  = findViewById(R.id.voiceButton);
        statusText   = findViewById(R.id.statusText);

        chatAdapter = new ChatAdapter(messages);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        recyclerView.setAdapter(chatAdapter);

        sendButton.setOnClickListener(v -> handleSend());
        voiceButton.setOnClickListener(v -> startVoiceInput());
    }

    // ── Text-to-Speech ────────────────────────────────────────
    private void initTTS() {
        tts = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS) {
                tts.setLanguage(new Locale("en", "IN"));
                tts.setSpeechRate(0.9f);
            }
        });
    }

    private void speak(String text) {
        // Strip markdown symbols before speaking
        String clean = text.replaceAll("[*#`]", "");
        if (clean.length() > 400) clean = clean.substring(0, 400) + "...";
        tts.speak(clean, TextToSpeech.QUEUE_FLUSH, null, null);
    }

    // ── Voice Input ───────────────────────────────────────────
    private void initSpeechRecognizer() {
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this);
        speechRecognizer.setRecognitionListener(new RecognitionListener() {
            @Override public void onReadyForSpeech(Bundle p) {
                setStatus("Listening... speak now");
                voiceButton.setImageResource(android.R.drawable.ic_btn_speak_now);
            }
            @Override public void onResults(Bundle results) {
                ArrayList<String> matches = results.getStringArrayList(
                        SpeechRecognizer.RESULTS_RECOGNITION);
                if (matches != null && !matches.isEmpty()) {
                    String spoken = matches.get(0);
                    inputField.setText(spoken);
                    handleSend();
                }
                voiceButton.setImageResource(android.R.drawable.ic_btn_speak_now);
                setStatus("Ready");
            }
            @Override public void onError(int error) {
                setStatus("Voice error. Try again.");
                voiceButton.setImageResource(android.R.drawable.ic_btn_speak_now);
            }
            @Override public void onBeginningOfSpeech() {}
            @Override public void onRmsChanged(float v) {}
            @Override public void onBufferReceived(byte[] b) {}
            @Override public void onEndOfSpeech() { setStatus("Processing voice..."); }
            @Override public void onPartialResults(Bundle b) {}
            @Override public void onEvent(int t, Bundle b) {}
        });
    }

    private void startVoiceInput() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, "Microphone permission required", Toast.LENGTH_SHORT).show();
            return;
        }
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, voiceLang);
        intent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1);
        speechRecognizer.startListening(intent);
        setStatus("Listening...");
    }

    // ── Message Handling ──────────────────────────────────────
    private void handleSend() {
        String input = inputField.getText().toString().trim();
        if (input.isEmpty()) return;

        inputField.setText("");
        addUserMessage(input);

        String lower = input.toLowerCase();

        // ── Built-in commands ──
        if (lower.startsWith("scan ")) {
            handleScanCommand(input.substring(5).trim());

        } else if (lower.equals("security")) {
            askGemini("Give me 5 important mobile security tips with brief explanations.");

        } else if (lower.startsWith("travel ")) {
            String dest = input.substring(7).trim();
            askGemini("Plan a complete 3-day trip to " + dest +
                    ". Include transport options with prices, hotel recommendations, " +
                    "day-wise itinerary, total estimated cost in INR.");

        } else if (lower.startsWith("content ")) {
            String topic = input.substring(8).trim();
            askGemini("Create a social media post about " + topic +
                    ". Include caption, 10 relevant hashtags, a meme idea, and a posting tip.");

        } else if (lower.startsWith("myname ")) {
            String name = input.substring(7).trim();
            prefs.edit().putString("user_name", name).apply();
            String reply = "Got it! I will call you " + name + " from now on.";
            addBotMessage(reply);
            speak(reply);

        } else if (lower.equals("hindi")) {
            voiceLang = "hi-IN";
            tts.setLanguage(new Locale("hi", "IN"));
            String reply = "Hindi mode activated. Ab Hindi mein baat karein!";
            addBotMessage(reply);
            speak(reply);

        } else if (lower.equals("telugu")) {
            voiceLang = "te-IN";
            tts.setLanguage(new Locale("te", "IN"));
            String reply = "Telugu mode activated. Ippudu Telugu lo maatladandi!";
            addBotMessage(reply);
            speak(reply);

        } else if (lower.equals("english")) {
            voiceLang = "en-IN";
            tts.setLanguage(new Locale("en", "IN"));
            addBotMessage("English mode activated.");

        } else if (lower.startsWith("child ")) {
            String query = input.substring(6).trim();
            if (!SecurityUtils.isChildSafe(query)) {
                String warning = "Child safety alert! This content has been blocked.";
                addBotMessage(warning);
                speak(warning);
            } else {
                askGemini("Answer this in a child-safe, educational way for a 10-year-old: " + query);
            }

        } else if (lower.equals("help")) {
            showHelp();

        } else {
            // Scan for threats first, then chat
            String url = SecurityUtils.extractUrl(input);
            if (url != null) {
                SecurityUtils.ScanResult result = SecurityUtils.checkUrl(url);
                if (!result.isSafe) {
                    String warning = "Security Warning! " + url + " looks dangerous. " + result.reason;
                    addBotMessage(warning);
                    speak("Warning! That link looks dangerous. Do not open it.");
                    return;
                }
            }
            askGemini(input);
        }
    }

    private void handleScanCommand(String url) {
        if (!url.startsWith("http")) url = "https://" + url;
        SecurityUtils.ScanResult result = SecurityUtils.checkUrl(url);
        String reply = result.isSafe
                ? "The URL appears safe. No threats detected."
                : "Warning! Suspicious URL. " + result.reason + ". Do not open it.";
        addBotMessage(reply);
        speak(reply);
    }

    // ── Gemini API Call ───────────────────────────────────────
    private void askGemini(String prompt) {
        setStatus("Suhrt AI is thinking...");
        geminiClient.sendMessage(prompt, new GeminiApiClient.ResponseCallback() {
            @Override
            public void onSuccess(String response) {
                mainHandler.post(() -> {
                    addBotMessage(response);
                    speak(response);
                    setStatus("Ready");
                });
            }
            @Override
            public void onError(String error) {
                mainHandler.post(() -> {
                    addBotMessage("Error: " + error);
                    setStatus("Ready");
                });
            }
        });
    }

    // ── Chat UI Helpers ───────────────────────────────────────
    private void addUserMessage(String text) {
        messages.add(new ChatMessage(text, ChatMessage.TYPE_USER));
        chatAdapter.notifyItemInserted(messages.size() - 1);
        recyclerView.scrollToPosition(messages.size() - 1);
    }

    private void addBotMessage(String text) {
        messages.add(new ChatMessage(text, ChatMessage.TYPE_BOT));
        chatAdapter.notifyItemInserted(messages.size() - 1);
        recyclerView.scrollToPosition(messages.size() - 1);
    }

    private void setStatus(String msg) {
        mainHandler.post(() -> statusText.setText(msg));
    }

    private void showHelp() {
        String help = "SUHRT AI COMMANDS:\n\n" +
                "• Type anything → Chat with AI\n" +
                "• voice button → Speak to Suhrt\n" +
                "• hindi / telugu / english → Change language\n" +
                "• scan <url> → Check URL safety\n" +
                "• security → Get security tips\n" +
                "• travel <place> → Plan a trip\n" +
                "• content <topic> → Create social post\n" +
                "• child <question> → Child-safe answer\n" +
                "• myname <name> → Set your name\n" +
                "• help → Show this menu";
        addBotMessage(help);
    }

    // ── Permissions ───────────────────────────────────────────
    private void requestPermissions() {
        String[] permissions = {
                Manifest.permission.RECORD_AUDIO,
                Manifest.permission.INTERNET,
                Manifest.permission.CAMERA,
        };
        List<String> needed = new ArrayList<>();
        for (String p : permissions) {
            if (ContextCompat.checkSelfPermission(this, p) != PackageManager.PERMISSION_GRANTED) {
                needed.add(p);
            }
        }
        if (!needed.isEmpty()) {
            ActivityCompat.requestPermissions(this,
                    needed.toArray(new String[0]), 100);
        }
    }

    // ── Lifecycle ─────────────────────────────────────────────
    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (tts != null) {
            tts.stop();
            tts.shutdown();
        }
        if (speechRecognizer != null) {
            speechRecognizer.destroy();
        }
    }
}
