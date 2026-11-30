package cl.niar.esferasredmi;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.SystemClock;
import android.provider.OpenableColumns;
import android.provider.Settings;
import android.text.InputType;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import rikka.shizuku.Shizuku;

public final class MainActivity extends Activity {
    private static final String TAG = "EsferasRedmi";
    private static final int SAVE_FACE = 1;
    private static final int NEARBY_REQUEST = 2;
    private static final int INSTALL_REQUEST = 3;
    private static final int CATALOG_REQUEST = 4;
    private static final int TRANSFER_CONTROL_REQUEST = 5;
    private static final int OPEN_FACE = 6;
    private static final int OPEN_KEY = 7;
    private static final int SAVE_KEY = 8;
    private static final int PAUSE_PERMISSION = 9;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final List<Button> actions = new ArrayList<>();
    private final Shizuku.OnRequestPermissionResultListener pausePermission = this::onPausePermission;
    private Button installButton;
    private Button saveButton;
    private Button convertButton;
    private Button builtinButton;
    private Button forgetButton;
    private Button pauseButton;
    private Button restoreButton;
    private TextView status;
    private TextView title;
    private TextView format;
    private TextView keyState;
    private ImageView preview;
    private FaceFile face;
    private FaceFile builtin;
    private String faceName;
    private byte[] catalogControl;
    private LinkKeyStore keys;
    private CompanionPause pause;
    private boolean pauseWithInstall;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        keys = new LinkKeyStore(this);
        pause = new CompanionPause(this);
        pauseWithInstall = getPreferences(MODE_PRIVATE).getBoolean("automatic_pause", false);
        Shizuku.addRequestPermissionResultListener(pausePermission);
        if (BuildConfig.DEBUG && getFileStreamPath(RedmiInstaller.CONTROL_FILE).isFile()) {
            try (DataInputStream input = new DataInputStream(openFileInput(RedmiInstaller.CONTROL_FILE))) {
                byte[] control = new byte[RedmiInstaller.CAPYBARA_SIZE];
                input.readFully(control);
                if (input.read() == -1 && RedmiInstaller.isCatalogBinary(control)) {
                    catalogControl = control;
                }
            } catch (IOException ignored) {
            }
        }
        createScreen();
        try (InputStream input = getAssets().open(LinternaFace.FILE_NAME)) {
            builtin = LinternaFace.parse(readFace(input));
            selectFace(builtin, LinternaFace.FILE_NAME);
            status.setText(pause.pending() ? R.string.pause_pending : R.string.initial_status);
        } catch (IOException error) {
            Log.e(TAG, "Face asset validation failed", error);
            status.setText(R.string.face_invalid);
        }
        setBusy(false);
    }

    @Override
    protected void onDestroy() {
        Shizuku.removeRequestPermissionResultListener(pausePermission);
        worker.shutdown();
        super.onDestroy();
    }

    private void selectFace(FaceFile selected, String name) {
        face = selected;
        faceName = name;
        boolean included = selected == builtin;
        title.setText(included ? getString(R.string.face_title) : name);
        format.setText(FaceFile.installable(selected.id)
                ? getString(R.string.face_id, selected.id)
                : getString(R.string.face_convert_needed, selected.id));
        preview.setVisibility(included ? View.VISIBLE : View.GONE);
    }

    private static byte[] readFace(InputStream input) throws IOException {
        ByteArrayOutputStream contents = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        for (int count; (count = input.read(buffer)) != -1; ) {
            if (count > FaceFile.MAX_BYTES - contents.size()) {
                throw new IOException("El .face supera el límite de tamaño de esta app.");
            }
            contents.write(buffer, 0, count);
        }
        return contents.toByteArray();
    }

    private void createScreen() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setGravity(Gravity.CENTER_HORIZONTAL);
        body.setPadding(dp(24), dp(24), dp(24), dp(24));
        scroll.addView(body);
        setContentView(scroll);

        TextView device = label(14, "#9DD8B4");
        device.setText(R.string.face_device);
        add(body, device, -1, -2, 0);

        title = label(34, "#F1FFF4");
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setText(R.string.face_title);
        add(body, title, -1, -2, dp(4));

        preview = new ImageView(this);
        preview.setBackground(background("#12261A", 30));
        preview.setClipToOutline(true);
        preview.setContentDescription(getString(R.string.face_preview));
        preview.setScaleType(ImageView.ScaleType.FIT_CENTER);
        try (InputStream image = getAssets().open("Linterna-Verde-vista.png")) {
            preview.setImageDrawable(Drawable.createFromStream(image, null));
        } catch (IOException error) {
            Log.w(TAG, "Preview unavailable", error);
        }
        int previewWidth = Math.min(dp(240), getResources().getDisplayMetrics().widthPixels - dp(48));
        add(body, preview, previewWidth, Math.round(previewWidth * 450f / 390), dp(18));

        format = label(14, "#9DD8B4");
        add(body, format, -1, -2, dp(14));

        installButton = button("#83EEA9", "#0A1711");
        installButton.setText(R.string.install_direct);
        installButton.setOnClickListener(view -> requestKey(INSTALL_REQUEST));
        actions.add(installButton);
        add(body, installButton, -1, -2, dp(22));

        status = label(14, "#B8CEBF");
        status.setAccessibilityLiveRegion(TextView.ACCESSIBILITY_LIVE_REGION_POLITE);
        add(body, status, -1, -2, dp(14));

        section(body, R.string.section_face);
        action(body, R.string.open_face, () -> chooseDocument(OPEN_FACE));
        convertButton = action(body, R.string.convert_face, this::convertFace);
        saveButton = action(body, R.string.save_face, this::chooseSaveLocation);
        builtinButton = action(body, R.string.use_builtin, () -> {
            selectFace(builtin, LinternaFace.FILE_NAME);
            setBusy(false);
            status.setText(R.string.initial_status);
        });

        section(body, R.string.key_title);
        keyState = label(14, "#B8CEBF");
        add(body, keyState, -1, -2, dp(8));
        action(body, R.string.get_key, () -> requestKey(OPEN_KEY));
        action(body, R.string.save_key, () -> requestKey(SAVE_KEY));
        forgetButton = action(body, R.string.forget_key, () -> new AlertDialog.Builder(this)
                .setTitle(R.string.forget_key)
                .setMessage(R.string.forget_key_help)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.forget_key, (dialog, which) -> runTask(() -> {
                    keys.forget();
                    return getString(R.string.key_forgotten);
                }))
                .show());

        section(body, R.string.section_bluetooth);
        pauseButton = action(body, R.string.pause_apps, this::managePause);
        restoreButton = action(body, R.string.restore_apps, () -> {
            if (authorizePause()) restoreApps();
        });
        action(body, R.string.bluetooth_check, this::checkClassic);
        action(body, R.string.check_catalog, () -> requestKey(CATALOG_REQUEST));
        if (catalogControl != null) {
            action(body, R.string.transfer_control, () -> requestKey(TRANSFER_CONTROL_REQUEST));
        }
    }

    private void section(LinearLayout body, int heading) {
        TextView title = label(18, "#F1FFF4");
        title.setText(heading);
        title.setAccessibilityHeading(true);
        add(body, title, -1, -2, dp(22));
    }

    private Button action(LinearLayout body, int name, Runnable run) {
        Button button = button("#183323", "#F1FFF4");
        button.setText(name);
        button.setOnClickListener(view -> run.run());
        actions.add(button);
        add(body, button, -1, -2, dp(8));
        return button;
    }

    private void checkClassic() {
        if (checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[] { Manifest.permission.BLUETOOTH_CONNECT }, NEARBY_REQUEST);
            return;
        }
        setBusy(true);
        status.setText(R.string.bluetooth_connecting);
        worker.execute(() -> {
            String result;
            try {
                result = getString(R.string.bluetooth_version, RedmiClassic.checkVersion(this));
            } catch (IOException | SecurityException error) {
                Log.i(TAG, "SPP check ended", error);
                result = error.getMessage() == null ? getString(R.string.install_error) : error.getMessage();
            }
            String message = result;
            runOnUiThread(() -> {
                if (!isDestroyed()) {
                    setBusy(false);
                    status.setText(message);
                }
            });
        });
    }

    @Override
    public void onRequestPermissionsResult(int request, String[] permissions, int[] grants) {
        super.onRequestPermissionsResult(request, permissions, grants);
        if (request != NEARBY_REQUEST && request != INSTALL_REQUEST && request != CATALOG_REQUEST
                && request != TRANSFER_CONTROL_REQUEST && request != OPEN_KEY && request != SAVE_KEY) {
            return;
        }
        if (grants.length != 1 || grants[0] != PackageManager.PERMISSION_GRANTED) {
            status.setText(R.string.bluetooth_permission);
        } else if (request != NEARBY_REQUEST) {
            requestKey(request);
        } else {
            checkClassic();
        }
    }

    private void requestKey(int request) {
        if (request == TRANSFER_CONTROL_REQUEST && catalogControl == null) return;
        if (checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[] { Manifest.permission.BLUETOOTH_CONNECT }, request);
            return;
        }
        if (request == OPEN_KEY) {
            new AlertDialog.Builder(this)
                    .setTitle(R.string.get_key)
                    .setMessage(R.string.import_key_help)
                    .setNegativeButton(android.R.string.cancel, null)
                    .setPositiveButton(R.string.choose_key_file, (dialog, which) -> chooseDocument(OPEN_KEY))
                    .show();
        } else if (request != SAVE_KEY && keys.hasKey()) {
            useKey(null, request, false);
        } else {
            showKeyDialog(request);
        }
    }

    private void showKeyDialog(int request) {
        EditText keyInput = new EditText(this);
        keyInput.setSingleLine();
        keyInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        keyInput.setImeOptions(EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        keyInput.setSaveEnabled(false);
        keyInput.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        LinearLayout content = new LinearLayout(this);
        content.setPadding(dp(24), dp(8), dp(24), 0);
        content.addView(keyInput, -1, -2);
        CheckBox remember = new CheckBox(this);
        remember.setText(R.string.remember_key);
        if (request != SAVE_KEY) content.addView(remember, -1, -2);
        int action = switch (request) {
            case SAVE_KEY -> R.string.save_key;
            case CATALOG_REQUEST -> R.string.check_catalog;
            case TRANSFER_CONTROL_REQUEST -> R.string.transfer_control;
            default -> R.string.install_direct;
        };
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.key_title)
                .setMessage(R.string.key_help)
                .setView(content)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(action, null)
                .create();
        dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        dialog.setOnDismissListener(ignored -> keyInput.getText().clear());
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(ignored -> {
            byte[] key = LinkKeyImport.parse(keyInput.getText());
            if (key == null) {
                keyInput.setError(getString(R.string.key_invalid));
                return;
            }
            dialog.dismiss();
            if (request == SAVE_KEY) {
                runTask(() -> saveKey(key));
            } else {
                useKey(key, request, remember.isChecked());
            }
        });
    }

    private String saveKey(byte[] key) throws IOException {
        try {
            keys.save(watchAddress(), key);
            return getString(R.string.key_saved);
        } finally {
            Arrays.fill(key, (byte) 0);
        }
    }

    private String watchAddress() throws IOException {
        return RedmiClassic.pairedWatch(this).getAddress();
    }

    private void useKey(byte[] entered, int request, boolean remember) {
        FaceFile selected = face;
        boolean usePause = request == INSTALL_REQUEST && pauseWithInstall;
        setBusy(true);
        status.setText(request == CATALOG_REQUEST ? R.string.check_catalog_running : R.string.install_authenticating);
        worker.execute(() -> {
            String result;
            byte[] key = entered;
            try {
                String address = watchAddress();
                if (key == null) key = keys.read(address);
                if (key == null) throw new IOException(getString(R.string.key_missing));
                if (usePause) pause.pause();
                if (request == CATALOG_REQUEST) {
                    RedmiInstaller.CatalogResult comparison = RedmiClassic.checkCatalogFace(this, key);
                    result = getString(comparison.installed ? R.string.check_catalog_present
                            : R.string.check_catalog_absent, comparison.status);
                    if (!comparison.transfer.isEmpty()) {
                        result += "\n" + comparison.transfer;
                    }
                } else if (request == TRANSFER_CONTROL_REQUEST) {
                    result = RedmiClassic.transferCatalogFace(this, catalogControl, key,
                            percent -> reportProgress(R.string.transfer_control_progress, percent));
                } else {
                    long start = SystemClock.elapsedRealtime();
                    boolean active = RedmiClassic.install(this, selected, key,
                            percent -> reportProgress(R.string.install_progress, percent));
                    long seconds = (SystemClock.elapsedRealtime() - start) / 1000;
                    result = getString(active ? R.string.install_activated : R.string.install_confirmed, selected.id);
                    result += "\n" + getString(R.string.install_duration, seconds / 60, seconds % 60);
                }
                if (remember) {
                    try {
                        keys.save(address, key);
                    } catch (IOException error) {
                        result += "\n" + getString(R.string.key_save_failed);
                    }
                }
            } catch (IOException error) {
                result = error.getMessage() == null ? getString(R.string.install_error) : error.getMessage();
            } catch (RuntimeException error) {
                result = getString(R.string.install_error);
            } finally {
                if (key != null) Arrays.fill(key, (byte) 0);
            }
            if (usePause && pause.pending()) {
                try {
                    pause.restore();
                } catch (IOException | RuntimeException error) {
                    result += "\n" + getString(R.string.pause_pending);
                }
            }
            String message = result;
            runOnUiThread(() -> {
                if (!isDestroyed()) {
                    setBusy(false);
                    status.setText(message);
                }
            });
        });
    }

    private void reportProgress(int progress, int percent) {
        runOnUiThread(() -> {
            if (!isDestroyed()) {
                status.setText(percent == 100 ? getString(R.string.install_verifying) : getString(progress, percent));
            }
        });
    }

    private void setBusy(boolean busy) {
        for (Button action : actions) action.setEnabled(!busy);
        installButton.setEnabled(!busy && face != null && FaceFile.installable(face.id) && !pause.pending());
        saveButton.setEnabled(!busy && face != null);
        convertButton.setEnabled(!busy && face != null);
        builtinButton.setEnabled(!busy && builtin != null && face != builtin);
        forgetButton.setVisibility(keys.hasKey() ? View.VISIBLE : View.GONE);
        restoreButton.setVisibility(pause.pending() ? View.VISIBLE : View.GONE);
        pauseButton.setText(pauseWithInstall ? R.string.pause_apps_on : R.string.pause_apps);
        keyState.setText(keys.hasKey() ? R.string.key_available : R.string.key_missing);
        if (busy) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        } else {
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }
    }

    private void managePause() {
        List<String> labels = new ArrayList<>();
        List<Runnable> choices = new ArrayList<>();
        labels.add(getString(pauseWithInstall ? R.string.pause_auto_off : R.string.pause_auto));
        choices.add(() -> {
            if (pauseWithInstall) selectAutomaticPause(false);
            else if (authorizePause()) selectAutomaticPause(true);
        });
        if (appInstalled(PauseService.MI_FITNESS)) {
            labels.add(getString(R.string.settings_mi_fitness));
            choices.add(() -> appSettings(PauseService.MI_FITNESS));
        }
        if (appInstalled(PauseService.NOTIFY)) {
            labels.add(getString(R.string.settings_notify));
            choices.add(() -> appSettings(PauseService.NOTIFY));
        }
        new AlertDialog.Builder(this).setTitle(R.string.pause_apps)
                .setItems(labels.toArray(new String[0]), (dialog, index) -> choices.get(index).run())
                .setNegativeButton(android.R.string.cancel, null).show();
    }

    private void onPausePermission(int request, int result) {
        if (request != PAUSE_PERMISSION || isDestroyed()) return;
        if (result != PackageManager.PERMISSION_GRANTED) {
            status.setText(R.string.pause_permission_denied);
        } else if (pause.pending()) {
            restoreApps();
        } else {
            selectAutomaticPause(true);
        }
    }

    private boolean authorizePause() {
        try {
            if (CompanionPause.supported()) {
                if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) return true;
                if (!Shizuku.shouldShowRequestPermissionRationale()) {
                    Shizuku.requestPermission(PAUSE_PERMISSION);
                    return false;
                }
            }
        } catch (RuntimeException ignored) {
            // Shizuku may have stopped between availability and the permission request.
        }
        new AlertDialog.Builder(this).setTitle(R.string.pause_apps)
                .setMessage(R.string.pause_setup)
                .setPositiveButton(android.R.string.ok, null).show();
        return false;
    }

    private void selectAutomaticPause(boolean enabled) {
        pauseWithInstall = enabled;
        getPreferences(MODE_PRIVATE).edit().putBoolean("automatic_pause", enabled).apply();
        setBusy(false);
        status.setText(enabled ? R.string.pause_armed : R.string.pause_disarmed);
    }

    private void restoreApps() {
        runTask(() -> {
            pause.restore();
            return getString(R.string.pause_restored);
        });
    }

    private boolean appInstalled(String name) {
        try {
            getPackageManager().getApplicationInfo(name, 0);
            return true;
        } catch (PackageManager.NameNotFoundException ignored) {
            return false;
        }
    }

    private void appSettings(String name) {
        try {
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", name, null)));
        } catch (ActivityNotFoundException ignored) {
            status.setText(R.string.pause_setup);
        }
    }

    private void convertFace() {
        EditText input = new EditText(this);
        input.setSingleLine();
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        int suggested = face.id >= FaceFile.MIN_ID && face.id < FaceFile.MAX_ID ? face.id + 1 : 10935;
        input.setText(Integer.toString(suggested));
        input.selectAll();
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle(R.string.convert_face)
                .setMessage(getString(R.string.convert_help, FaceFile.MIN_ID, FaceFile.MAX_ID))
                .setView(input)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.convert_confirm, null).create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            try {
                int next = Integer.parseInt(input.getText().toString());
                FaceFile converted = face.withId(next);
                if (converted != face) selectFace(converted, convertedName(next));
                setBusy(false);
                status.setText(getString(R.string.convert_done, next));
                dialog.dismiss();
            } catch (NumberFormatException error) {
                input.setError(getString(R.string.convert_invalid));
            } catch (IOException error) {
                input.setError(error.getMessage());
            }
        });
    }

    private String convertedName(int id) {
        String name = faceName.replaceFirst("(?i)\\.face$", "");
        name = name.replaceFirst("-" + face.id + "$", "");
        if (name.length() > 100) name = name.substring(0, 100);
        return name + "-" + id + ".face";
    }

    private void chooseDocument(int request) {
        Intent open = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
        try {
            startActivityForResult(open, request);
        } catch (ActivityNotFoundException ignored) {
            status.setText(R.string.document_error);
        }
    }

    private void chooseSaveLocation() {
        Intent save = new Intent(Intent.ACTION_CREATE_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE)
                .setType(LinternaFace.MIME_TYPE)
                .putExtra(Intent.EXTRA_TITLE, faceName);
        try {
            startActivityForResult(save, SAVE_FACE);
        } catch (ActivityNotFoundException ignored) {
            status.setText(R.string.save_error);
        }
    }

    private interface FileAction {
        String run() throws IOException;
    }

    private void runTask(FileAction action) {
        setBusy(true);
        worker.execute(() -> {
            String result;
            try {
                result = action.run();
            } catch (IOException | RuntimeException error) {
                result = error instanceof IOException && error.getMessage() != null
                        ? error.getMessage() : getString(R.string.document_error);
            }
            String message = result;
            runOnUiThread(() -> {
                if (!isDestroyed()) {
                    setBusy(false);
                    status.setText(message);
                }
            });
        });
    }

    private InputStream openDocument(Uri uri) throws IOException {
        InputStream input = getContentResolver().openInputStream(uri);
        if (input == null) throw new IOException(getString(R.string.document_error));
        return input;
    }

    private String documentName(Uri uri) {
        try (Cursor cursor = getContentResolver().query(uri,
                new String[] { OpenableColumns.DISPLAY_NAME }, null, null, null)) {
            if (cursor != null && cursor.moveToFirst() && cursor.getString(0) != null) {
                return cursor.getString(0).replaceAll("[\\p{Cntrl}/\\\\]", "_");
            }
        }
        return "Esfera.face";
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        if (requestCode == OPEN_FACE) {
            status.setText(R.string.opening_face);
            runTask(() -> {
                try (InputStream input = openDocument(uri)) {
                    FaceFile selected = FaceFile.parse(readFace(input));
                    String name = documentName(uri);
                    runOnUiThread(() -> {
                        if (!isDestroyed()) selectFace(selected, name);
                    });
                    return getString(FaceFile.installable(selected.id) ? R.string.face_opened
                            : R.string.face_opened_convert);
                }
            });
        } else if (requestCode == OPEN_KEY) {
            status.setText(R.string.importing_key);
            runTask(() -> {
                String address = watchAddress();
                byte[] key = null;
                try (InputStream input = openDocument(uri)) {
                    key = LinkKeyImport.read(input, address);
                    keys.save(address, key);
                    return getString(R.string.key_imported);
                } finally {
                    if (key != null) Arrays.fill(key, (byte) 0);
                }
            });
        } else if (requestCode == SAVE_FACE && face != null) {
            byte[] contents = face.bytes;
            runTask(() -> {
                try (OutputStream output = getContentResolver().openOutputStream(uri, "wt")) {
                    if (output == null) throw new IOException(getString(R.string.save_error));
                    output.write(contents);
                }
                return getString(R.string.save_ok);
            });
        }
    }

    private TextView label(int size, String color) {
        TextView label = new TextView(this);
        label.setTextSize(size);
        label.setTextColor(Color.parseColor(color));
        label.setGravity(Gravity.CENTER);
        return label;
    }

    private Button button(String surface, String text) {
        Button button = new Button(this);
        button.setAllCaps(false);
        button.setMinHeight(dp(52));
        button.setTextSize(16);
        button.setTextColor(Color.parseColor(text));
        button.setBackground(new RippleDrawable(ColorStateList.valueOf(0x337BE4A4),
                background(surface, 14), null));
        return button;
    }

    private GradientDrawable background(String color, int radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(Color.parseColor(color));
        drawable.setCornerRadius(dp(radius));
        return drawable;
    }

    private static void add(LinearLayout parent, View view, int width, int height, int top) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(width, height);
        params.topMargin = top;
        parent.addView(view, params);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
