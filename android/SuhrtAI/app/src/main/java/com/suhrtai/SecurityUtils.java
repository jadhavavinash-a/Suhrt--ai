package com.suhrtai;

import java.util.regex.Pattern;

// URL and text threat detection utility
public class SecurityUtils {

    // Patterns that indicate suspicious/dangerous URLs
    private static final String[] SUSPICIOUS_PATTERNS = {
        "bit\\.ly", "tinyurl\\.com",
        "free.?prize", "you.?won", "click.?here",
        "\\.tk/", "\\.xyz/",
        "login.*paypal", "secure.*bank.*update",
        "download.*exe", "verify.*account",
        "urgent.*action", "your.*account.*suspended"
    };

    public static class ScanResult {
        public boolean isSafe;
        public String  reason;

        ScanResult(boolean isSafe, String reason) {
            this.isSafe = isSafe;
            this.reason = reason;
        }
    }

    // Check if a URL is suspicious
    public static ScanResult checkUrl(String url) {
        for (String pattern : SUSPICIOUS_PATTERNS) {
            if (Pattern.compile(pattern, Pattern.CASE_INSENSITIVE).matcher(url).find()) {
                return new ScanResult(false, "Suspicious pattern detected: " + pattern);
            }
        }
        return new ScanResult(true, "No threats detected");
    }

    // Extract first URL from text
    public static String extractUrl(String text) {
        Pattern urlPattern = Pattern.compile("https?://\\S+|www\\.\\S+");
        java.util.regex.Matcher m = urlPattern.matcher(text);
        return m.find() ? m.group() : null;
    }

    // Check if content is child-safe
    private static final String[] BLOCKED_KEYWORDS = {
        "violence", "adult content", "gambling", "drugs",
        "xxx", "18+", "hack", "piracy", "explicit"
    };

    public static boolean isChildSafe(String text) {
        String lower = text.toLowerCase();
        for (String kw : BLOCKED_KEYWORDS) {
            if (lower.contains(kw)) return false;
        }
        return true;
    }
}
