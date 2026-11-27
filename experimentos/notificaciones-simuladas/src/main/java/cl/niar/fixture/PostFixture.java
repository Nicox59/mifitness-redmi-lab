package cl.niar.fixture;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Person;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;

public final class PostFixture extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        int stage = intent.getIntExtra("stage", 1);
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel("test", "Test", NotificationManager.IMPORTANCE_DEFAULT));
        if (stage == 0) {
            manager.cancel(101);
            return;
        }
        Person self = new Person.Builder().setName("Yo").build();
        Person camila = new Person.Builder().setName("Camila Fixture").build();
        Person diego = new Person.Builder().setName("Diego Fixture").build();
        if (stage == 1) {
            postGroup(manager, context, self, camila, diego, false);
            post(manager, context, 102, self, diego, "Diego Fixture", "Otro chat");
            manager.notify(200, builder(context).setGroup("chats").setGroupSummary(true)
                    .setContentTitle("Resumen general").setContentText("No se replica").build());
        } else if (stage == 2) {
            postGroup(manager, context, self, camila, diego, true);
        } else if (stage == 3) {
            post(manager, context, 103, self, camila, "Ventana de mensajes",
                    "M1", "M2", "M3", "M4", "M5", "M6", "M7", "M8");
        } else if (stage == 4) {
            String longMessage = "Esta línea supera el espacio habitual que suele estar disponible en una vista de reloj y contiene un emoji al final 🛠";
            post(manager, context, 103, self, camila, "Ventana de mensajes",
                    "ANTIGUO " + longMessage, "INTERMEDIO " + longMessage, "RECIENTE " + longMessage,
                    "NUEVO " + longMessage, "Última confirmación");
        }
    }

    private static void postGroup(NotificationManager manager, Context context, Person self,
                                  Person camila, Person diego, boolean update) {
        long time = 1_700_000_000_000L;
        Notification.MessagingStyle style = new Notification.MessagingStyle(self)
                .setConversationTitle("Equipo Fixture 💻").setGroupConversation(true)
                .addMessage("Mensaje A", time, camila)
                .addMessage("Mensaje B", time + 1000, camila)
                .addMessage(new Notification.MessagingStyle.Message("", time + 2000, camila)
                        .setData("image/jpeg", Uri.parse("android.resource://android/drawable/ic_dialog_email")))
                .addMessage("Mensaje C", time + 3000, diego);
        if (update) {
            style.addMessage("Mensaje D", time + 4000, diego);
            style.addMessage("Mensaje E", time + 5000, camila);
        }
        manager.notify(101, builder(context).setGroup("chats")
                .setCategory(Notification.CATEGORY_MESSAGE).setStyle(style).build());
    }

    private static void post(NotificationManager manager, Context context, int id, Person self,
                             Person sender, String title, String... messages) {
        Notification.MessagingStyle style = new Notification.MessagingStyle(self);
        for (int i = 0; i < messages.length; i++) {
            style.addMessage(messages[i], 1_700_000_000_000L + i * 1000L, sender);
        }
        manager.notify(id, builder(context).setContentTitle(title).setGroup("chats")
                .setCategory(Notification.CATEGORY_MESSAGE).setStyle(style).build());
    }

    private static Notification.Builder builder(Context context) {
        return new Notification.Builder(context, "test").setSmallIcon(android.R.drawable.ic_dialog_email);
    }
}
