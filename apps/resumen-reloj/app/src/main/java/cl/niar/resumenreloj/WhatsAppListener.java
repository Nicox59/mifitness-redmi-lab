package cl.niar.resumenreloj;

import android.app.Notification;
import android.app.PendingIntent;
import android.app.Person;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Parcelable;
import android.os.SystemClock;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import cl.niar.resumenreloj.ConversationPreview.MessageLine;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class WhatsAppListener extends NotificationListenerService {
    private static final long QUIET_MS = 2_500;
    private static final long MAX_WAIT_MS = 8_000;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Map<String, Conversation> chats = new HashMap<>();
    private SummaryNotifications notifications;

    @Override
    public void onListenerConnected() {
        notifications = new SummaryNotifications(this);
        notifications.clearChatSummaries();
    }

    @Override
    public void onListenerDisconnected() {
        handler.removeCallbacksAndMessages(null);
        chats.clear();
        if (notifications != null) {
            notifications.clearChatSummaries();
            notifications = null;
        }
    }

    @Override
    public void onNotificationPosted(StatusBarNotification posted, RankingMap rankings) {
        if (notifications == null || !isWhatsApp(posted)) {
            return;
        }
        Notification original = posted.getNotification();
        if ((original.flags & Notification.FLAG_GROUP_SUMMARY) != 0) {
            return;
        }
        Bundle extras = original.extras;
        if (extras == null) {
            return;
        }

        String identity = conversationKey(posted);
        if (original.visibility == Notification.VISIBILITY_SECRET || isHiddenByPolicy(posted, rankings)) {
            clearConversation(identity);
            return;
        }

        Parcelable[] bundles = extras.getParcelableArray(Notification.EXTRA_MESSAGES);
        String groupTitle = ConversationPreview.clean(extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE), 48);
        boolean group = extras.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION, !groupTitle.isEmpty());
        String title = group && !groupTitle.isEmpty()
                ? groupTitle : ConversationPreview.clean(extras.getCharSequence(Notification.EXTRA_TITLE), 48);
        if (title.isEmpty()) {
            return;
        }

        List<MessageLine> messages = new ArrayList<>();
        if (bundles != null) {
            for (var message : Notification.MessagingStyle.Message.getMessagesFromBundleArray(bundles)) {
                Person sender = message.getSenderPerson();
                if (sender == null) {
                    continue;
                }
                String line = ConversationPreview.messageText(message.getText(), message.getDataMimeType());
                if (!line.isEmpty()) {
                    String name = group ? ConversationPreview.clean(sender.getName(), 32) : "";
                    String senderId = sender.getKey();
                    if (senderId == null || senderId.isEmpty()) {
                        String uri = sender.getUri();
                        senderId = uri == null || uri.isEmpty() ? String.valueOf(sender.getName()) : uri;
                    }
                    messages.add(new MessageLine(name, senderId, line, message.getTimestamp()));
                }
            }
        } else if (Notification.CATEGORY_MESSAGE.equals(original.category)) {
            String line = ConversationPreview.messageText(extras.getCharSequence(Notification.EXTRA_TEXT), null);
            if (!line.isEmpty()) {
                messages.add(new MessageLine("", "", line, posted.getPostTime()));
            }
        }

        if (messages.isEmpty()) {
            return;
        }
        Conversation chat = chats.computeIfAbsent(identity, Conversation::new);
        chat.sourceKey = posted.getKey();
        chat.title = title;
        chat.openChat = original.contentIntent;
        if (bundles != null && messages.size() > 1) {
            chat.lines.clear();
        }
        for (MessageLine message : messages) {
            if (!chat.lines.contains(message)) {
                chat.lines.add(message);
            }
        }
        chat.lines.sort(Comparator.comparingLong(MessageLine::time));
        if (chat.lines.size() > ConversationPreview.MAX_MESSAGES) {
            chat.lines.subList(0, chat.lines.size() - ConversationPreview.MAX_MESSAGES).clear();
        }
        schedule(chat);
    }

    @Override
    public void onNotificationRemoved(StatusBarNotification removed) {
        if (notifications == null || !isWhatsApp(removed)) {
            return;
        }
        String identity = conversationKey(removed);
        Conversation chat = chats.get(identity);
        if (chat != null && removed.getKey().equals(chat.sourceKey)) {
            clearConversation(identity);
        }
    }

    private void clearConversation(String identity) {
        Conversation removed = chats.remove(identity);
        if (removed != null) {
            handler.removeCallbacks(removed.publish);
            notifications.remove(removed.tag);
        }
    }

    private void schedule(Conversation chat) {
        List<MessageLine> next = new ArrayList<>(chat.lines);
        if (next.equals(chat.pending)) {
            return;
        }
        handler.removeCallbacks(chat.publish);
        if (next.equals(chat.lastPublished) && chat.title.equals(chat.lastPublishedTitle)) {
            chat.pending = null;
            chat.batchStart = 0;
            return;
        }
        long now = SystemClock.uptimeMillis();
        if (chat.batchStart == 0) {
            chat.batchStart = now;
        }
        chat.pending = next;
        handler.postAtTime(chat.publish, Math.min(now + QUIET_MS, chat.batchStart + MAX_WAIT_MS));
    }

    private static boolean isWhatsApp(StatusBarNotification notification) {
        return "com.whatsapp".equals(notification.getPackageName())
                || "com.whatsapp.w4b".equals(notification.getPackageName());
    }

    private static boolean isHiddenByPolicy(StatusBarNotification posted, RankingMap rankings) {
        if (Build.VERSION.SDK_INT < 31 || rankings == null) {
            return false;
        }
        Ranking ranking = new Ranking();
        return rankings.getRanking(posted.getKey(), ranking)
                && ranking.getLockscreenVisibilityOverride() == Notification.VISIBILITY_SECRET;
    }

    private static String conversationKey(StatusBarNotification posted) {
        String shortcut = posted.getNotification().getShortcutId();
        return shortcut == null ? posted.getKey()
                : posted.getUser() + "|" + posted.getPackageName() + "|" + shortcut;
    }

    private final class Conversation {
        final String tag;
        final List<MessageLine> lines = new ArrayList<>();
        final Runnable publish = this::publishSummary;
        String sourceKey;
        String title;
        PendingIntent openChat;
        long batchStart;
        List<MessageLine> pending;
        List<MessageLine> lastPublished = Collections.emptyList();
        String lastPublishedTitle = "";

        Conversation(String identity) {
            tag = UUID.nameUUIDFromBytes(identity.getBytes(StandardCharsets.UTF_8)).toString();
        }

        private void publishSummary() {
            notifications.post(tag, title, pending, openChat);
            lastPublished = pending;
            lastPublishedTitle = title;
            pending = null;
            batchStart = 0;
        }
    }
}
