package cl.niar.resumenreloj;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;

import java.util.List;

final class SummaryNotifications {
    private static final String CHANNEL = "chat_summaries";
    static final String DEMO_TAG = "demo";

    private final Context context;
    private final NotificationManager manager;

    SummaryNotifications(Context context) {
        this.context = context;
        manager = context.getSystemService(NotificationManager.class);
        NotificationChannel channel = new NotificationChannel(
                CHANNEL, "Resúmenes de chat", NotificationManager.IMPORTANCE_DEFAULT);
        channel.setSound(null, null);
        channel.enableVibration(false);
        channel.setLockscreenVisibility(Notification.VISIBILITY_PRIVATE);
        manager.createNotificationChannel(channel);
    }

    boolean canPost() {
        return manager.areNotificationsEnabled()
                && manager.getNotificationChannel(CHANNEL).getImportance()
                != NotificationManager.IMPORTANCE_NONE;
    }

    void post(String tag, String title, List<ConversationPreview.MessageLine> messages, PendingIntent openChat) {
        if (!canPost()) {
            return;
        }
        CharSequence body = ConversationPreview.format(messages);
        Notification publicVersion = new Notification.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_chat)
                .setContentTitle("Resumen para reloj")
                .setContentText("Hay mensajes nuevos")
                .build();
        Notification.Builder summary = new Notification.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_chat)
                .setContentTitle(title)
                .setContentText(body.toString())
                .setStyle(new Notification.BigTextStyle().bigText(body))
                .setCategory(Notification.CATEGORY_MESSAGE)
                .setVisibility(Notification.VISIBILITY_PRIVATE)
                .setPublicVersion(publicVersion);
        if (openChat != null) {
            summary.setContentIntent(openChat);
        }
        manager.notify(tag, idFor(tag), summary.build());
    }

    void remove(String tag) {
        manager.cancel(tag, idFor(tag));
    }

    void clearChatSummaries() {
        for (var active : manager.getActiveNotifications()) {
            if (CHANNEL.equals(active.getNotification().getChannelId()) && !DEMO_TAG.equals(active.getTag())) {
                manager.cancel(active.getTag(), active.getId());
            }
        }
    }

    private static int idFor(String tag) {
        return DEMO_TAG.equals(tag) ? 1 : tag.hashCode() & 0x7ffffffe;
    }
}
