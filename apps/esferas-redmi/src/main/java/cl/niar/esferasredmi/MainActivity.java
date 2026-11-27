package cl.niar.esferasredmi;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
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
import java.util.Arrays;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MainActivity extends Activity {
    private static final String TAG = "EsferasRedmi";
    private static final int SAVE_FACE = 1;
    private static final int NEARBY_REQUEST = 2;
    private static final int INSTALL_REQUEST = 3;
    private static final int CATALOG_REQUEST = 4;
    private static final int TRANSFER_CONTROL_REQUEST = 5;
    private static final int MAX_FACE_BYTES = 1024 * 1024;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private Button installButton;
    private Button saveButton;
    private Button checkButton;
    private Button catalogButton;
    private Button transferControlButton;
    private TextView status;
    private byte[] face;
    private byte[] catalogControl;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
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
            ByteArrayOutputStream contents = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int count;
            while ((count = input.read(buffer)) != -1) {
                if (count > MAX_FACE_BYTES - contents.size()) {
                    throw new IOException("Unexpected file size");
                }
                contents.write(buffer, 0, count);
            }
            byte[] asset = contents.toByteArray();
            LinternaFace.verify(asset);
            face = asset;
            status.setText(R.string.initial_status);
        } catch (IOException error) {
            Log.e(TAG, "Face asset validation failed", error);
            status.setText(R.string.face_invalid);
        }
        installButton.setEnabled(face != null);
        saveButton.setEnabled(face != null);
    }

    @Override
    protected void onDestroy() {
        worker.shutdownNow();
        super.onDestroy();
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

        TextView title = label(34, "#F1FFF4");
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setText(R.string.face_title);
        add(body, title, -1, -2, dp(4));

        ImageView preview = new ImageView(this);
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

        TextView format = label(14, "#9DD8B4");
        format.setText(getString(R.string.face_id, LinternaFace.ID));
        add(body, format, -1, -2, dp(14));

        installButton = button("#83EEA9", "#0A1711");
        installButton.setText(R.string.install_direct);
        installButton.setOnClickListener(view -> requestKey(INSTALL_REQUEST));
        add(body, installButton, -1, -2, dp(22));

        saveButton = button("#183323", "#F1FFF4");
        saveButton.setText(R.string.save_face);
        saveButton.setOnClickListener(view -> chooseSaveLocation());
        add(body, saveButton, -1, -2, dp(8));

        checkButton = button("#183323", "#F1FFF4");
        checkButton.setText(R.string.bluetooth_check);
        checkButton.setOnClickListener(view -> checkClassic());
        add(body, checkButton, -1, -2, dp(8));

        catalogButton = button("#183323", "#F1FFF4");
        catalogButton.setText(R.string.check_catalog);
        catalogButton.setOnClickListener(view -> requestKey(CATALOG_REQUEST));
        add(body, catalogButton, -1, -2, dp(8));

        if (catalogControl != null) {
            transferControlButton = button("#183323", "#F1FFF4");
            transferControlButton.setText(R.string.transfer_control);
            transferControlButton.setOnClickListener(view -> requestKey(TRANSFER_CONTROL_REQUEST));
            add(body, transferControlButton, -1, -2, dp(8));
        }

        status = label(14, "#B8CEBF");
        status.setAccessibilityLiveRegion(TextView.ACCESSIBILITY_LIVE_REGION_POLITE);
        add(body, status, -1, -2, dp(14));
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
                && request != TRANSFER_CONTROL_REQUEST) {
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
        EditText keyInput = new EditText(this);
        keyInput.setSingleLine();
        keyInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        keyInput.setImeOptions(EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        keyInput.setSaveEnabled(false);
        keyInput.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        LinearLayout content = new LinearLayout(this);
        content.setPadding(dp(24), dp(8), dp(24), 0);
        content.addView(keyInput, -1, -2);
        int action = switch (request) {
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
            byte[] key = parseKey(keyInput.getText());
            if (key == null) {
                keyInput.setError(getString(R.string.key_invalid));
                return;
            }
            dialog.dismiss();
            useKey(key, request);
        });
    }

    private static byte[] parseKey(CharSequence input) {
        int offset = input.length() == 34 && input.charAt(0) == '0'
                && (input.charAt(1) == 'x' || input.charAt(1) == 'X') ? 2 : 0;
        if (input.length() - offset != 32) {
            return null;
        }
        byte[] key = new byte[16];
        for (int i = 0; i < key.length; i++) {
            int hi = Character.digit(input.charAt(offset + 2 * i), 16);
            int lo = Character.digit(input.charAt(offset + 2 * i + 1), 16);
            if (hi < 0 || lo < 0) {
                Arrays.fill(key, (byte) 0);
                return null;
            }
            key[i] = (byte) ((hi << 4) | lo);
        }
        return key;
    }

    private void useKey(byte[] key, int request) {
        setBusy(true);
        status.setText(request == CATALOG_REQUEST ? R.string.check_catalog_running : R.string.install_authenticating);
        worker.execute(() -> {
            String result;
            try {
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
                    boolean active = RedmiClassic.install(this, face, key,
                            percent -> reportProgress(R.string.install_progress, percent));
                    result = getString(active ? R.string.install_activated : R.string.install_confirmed);
                }
            } catch (IOException error) {
                result = error.getMessage() == null ? getString(R.string.install_error) : error.getMessage();
            } catch (RuntimeException error) {
                result = getString(R.string.install_error);
            } finally {
                Arrays.fill(key, (byte) 0);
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
        checkButton.setEnabled(!busy);
        catalogButton.setEnabled(!busy);
        if (transferControlButton != null) transferControlButton.setEnabled(!busy);
        installButton.setEnabled(!busy && face != null);
        saveButton.setEnabled(!busy && face != null);
        if (busy) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        } else {
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }
    }

    private void chooseSaveLocation() {
        Intent save = new Intent(Intent.ACTION_CREATE_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE)
                .setType(LinternaFace.MIME_TYPE)
                .putExtra(Intent.EXTRA_TITLE, LinternaFace.FILE_NAME);
        try {
            startActivityForResult(save, SAVE_FACE);
        } catch (ActivityNotFoundException ignored) {
            status.setText(R.string.save_error);
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != SAVE_FACE || resultCode != RESULT_OK || data == null) {
            return;
        }
        if (face == null || data.getData() == null) {
            status.setText(R.string.save_error);
            return;
        }
        try (OutputStream output = getContentResolver().openOutputStream(data.getData(), "wt")) {
            if (output == null) {
                throw new IOException("Cannot open selected document");
            }
            output.write(face);
        } catch (IOException | SecurityException error) {
            Log.e(TAG, "Unable to save face", error);
            status.setText(R.string.save_error);
            return;
        }
        status.setText(R.string.save_ok);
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
