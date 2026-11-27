package cl.niar.resumenreloj;

import android.Manifest;
import android.app.Activity;
import android.app.NotificationManager;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import cl.niar.resumenreloj.ConversationPreview.MessageLine;

import java.util.ArrayList;
import java.util.List;

public final class MainActivity extends Activity {
    private static final int ASK_NOTIFICATION_PERMISSION = 1;
    private static final String DEMO_TITLE = "Prueba · Equipo de taller 💻";
    private static final List<MessageLine> DEMO_MESSAGES = List.of(
            new MessageLine("Camila", "camila", "Ya armé el soporte.", 1L),
            new MessageLine("Camila", "camila", "Quedó firme con los tornillos cortos.", 2L),
            new MessageLine("Camila", "camila", ConversationPreview.messageText(null, "image/jpeg"), 3L),
            new MessageLine("Diego", "diego", "Se ve bien. Lo probamos mañana.", 4L));

    private SummaryNotifications notifications;
    private LinearLayout content;
    private Button sendPermission;
    private Button listenPermission;
    private Button demoButton;
    private Button updateButton;
    private boolean demoSent;

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        notifications = new SummaryNotifications(this);
        demoSent = state != null && state.getBoolean("demoSent");
        ScrollView screen = new ScrollView(this);
        screen.setBackgroundColor(Color.rgb(248, 249, 252));
        screen.setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        screen.setOnApplyWindowInsetsListener((view, insets) -> {
            view.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                    insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            return insets;
        });
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(24), dp(28), dp(24), dp(24));
        screen.addView(content);
        setContentView(screen);

        addText("Resumen para reloj", 28, true, 0);
        addText("Muestra hasta siete mensajes recientes por chat, con los remitentes en los grupos.", 16, false, 8);

        addText("Prueba en tu reloj", 20, true, 26);
        addText("Permite los avisos y envía el aviso de prueba. En Mi Fitness, entra en Dispositivo → "
                + "Notificaciones y llamadas → Notificaciones de aplicaciones y habilita Resumen para reloj.",
                15, false, 6);
        sendPermission = addButton("Permitir avisos", this::requestNotificationPermission);
        demoButton = addButton("Enviar aviso de prueba", this::sendDemo);
        updateButton = addButton("Actualizar el mismo aviso", this::updateDemo);

        addText("Activar para WhatsApp", 20, true, 26);
        addText("Cuando los avisos de prueba lleguen, activa el acceso a notificaciones para esta app. "
                + "En Mi Fitness, desactiva el envío directo de WhatsApp al reloj para evitar avisos duplicados.",
                15, false, 6);
        listenPermission = addButton("Abrir acceso a notificaciones", () ->
                startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        addText("Si Android indica que el ajuste está restringido, puedes habilitarlo desde la ficha de "
                + "esta app en Ajustes → Aplicaciones → menú ⋮.", 14, false, 8);
        addText("El texto se procesa en el teléfono. La app usa las notificaciones que publica WhatsApp.",
                14, false, 12);
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateControls();
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        state.putBoolean("demoSent", demoSent);
        super.onSaveInstanceState(state);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        updateControls();
    }

    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 && !notifications.canPost()
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, ASK_NOTIFICATION_PERMISSION);
            return;
        }
        startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()));
    }

    private void updateControls() {
        boolean canPost = notifications.canPost();
        demoButton.setEnabled(canPost);
        updateButton.setEnabled(canPost && demoSent);
        sendPermission.setText(canPost ? "Ajustes de avisos" : "Permitir avisos");
        var listener = new ComponentName(this, WhatsAppListener.class);
        boolean listening = getSystemService(NotificationManager.class)
                .isNotificationListenerAccessGranted(listener);
        listenPermission.setText(listening ? "Acceso concedido · Abrir ajustes" : "Abrir acceso a notificaciones");
    }

    private void sendDemo() {
        notifications.post(SummaryNotifications.DEMO_TAG, DEMO_TITLE, DEMO_MESSAGES, null);
        demoSent = true;
        updateControls();
        Toast.makeText(this, "Aviso publicado", Toast.LENGTH_SHORT).show();
    }

    private void updateDemo() {
        var updated = new ArrayList<>(DEMO_MESSAGES);
        updated.add(new MessageLine("Diego", "diego", "Llevo la llave Allen.", 5L));
        notifications.post(SummaryNotifications.DEMO_TAG, DEMO_TITLE, updated, null);
        Toast.makeText(this, "Aviso actualizado", Toast.LENGTH_SHORT).show();
    }

    private void addText(String text, int sp, boolean bold, int marginTop) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(sp);
        view.setTextColor(Color.rgb(31, 42, 59));
        if (bold) {
            view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        }
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(-1, -2);
        size.topMargin = dp(marginTop);
        content.addView(view, size);
    }

    private Button addButton(String label, Runnable action) {
        Button button = new Button(this);
        button.setAllCaps(false);
        button.setText(label);
        button.setOnClickListener(view -> action.run());
        content.addView(button, new LinearLayout.LayoutParams(-1, -2));
        return button;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
