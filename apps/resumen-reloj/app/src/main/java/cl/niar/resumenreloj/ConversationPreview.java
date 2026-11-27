package cl.niar.resumenreloj;

import android.graphics.Typeface;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.StyleSpan;

import java.util.List;

final class ConversationPreview {
    static final int MAX_MESSAGES = 7;
    private static final int MAX_BODY_LENGTH = 320;
    private static final int MAX_MESSAGE_LENGTH = 104;

    record MessageLine(String sender, String senderId, String text, long time) {}

    static CharSequence format(List<MessageLine> messages) {
        for (int start = Math.max(0, messages.size() - MAX_MESSAGES); start < messages.size(); start++) {
            SpannableStringBuilder body = render(messages.subList(start, messages.size()));
            if (body.length() <= MAX_BODY_LENGTH) {
                return body;
            }
        }
        return "";
    }

    private static SpannableStringBuilder render(List<MessageLine> messages) {
        SpannableStringBuilder body = new SpannableStringBuilder();
        String previousSender = "";
        for (MessageLine message : messages) {
            if (body.length() > 0) {
                body.append('\n');
            }
            if (!message.sender().isEmpty() && !message.senderId().equals(previousSender)) {
                int start = body.length();
                body.append(message.sender());
                body.setSpan(new StyleSpan(Typeface.BOLD), start, body.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                body.append('\n');
            }
            body.append(message.text());
            previousSender = message.senderId();
        }
        return body;
    }

    static String messageText(CharSequence text, String mimeType) {
        String line = clean(text, MAX_MESSAGE_LENGTH);
        if (!line.isEmpty() || mimeType == null) {
            return line;
        }
        if (mimeType.startsWith("image/")) {
            return "📷 Envió una foto.";
        }
        if (mimeType.startsWith("video/")) {
            return "🎥 Envió un video.";
        }
        if (mimeType.startsWith("audio/")) {
            return "🎧 Envió un audio.";
        }
        return "📎 Envió un archivo.";
    }

    static String clean(CharSequence text, int max) {
        if (text == null) {
            return "";
        }
        String line = text.toString().replaceAll("\\s+", " ").trim();
        if (line.codePointCount(0, line.length()) <= max) {
            return line;
        }
        return line.substring(0, line.offsetByCodePoints(0, max - 1)).trim() + "…";
    }
}
