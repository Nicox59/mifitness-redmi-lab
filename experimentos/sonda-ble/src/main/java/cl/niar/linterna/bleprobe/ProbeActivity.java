package cl.niar.linterna.bleprobe;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothGatt;
import android.bluetooth.BluetoothGattCallback;
import android.bluetooth.BluetoothGattService;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothProfile;
import android.bluetooth.le.BluetoothLeScanner;
import android.bluetooth.le.ScanCallback;
import android.bluetooth.le.ScanRecord;
import android.bluetooth.le.ScanResult;
import android.bluetooth.le.ScanSettings;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.List;
import java.util.Locale;

public final class ProbeActivity extends Activity {
    private static final String TAG = "LinternaBleProbe";
    private static final int NEARBY_PERMISSION = 1;
    private static final int SCAN_PERMISSION = 2;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable timeout = () -> finishProbe("La consulta Bluetooth agotó el tiempo.");
    private TextView report;
    private Button start;
    private Button search;
    private BluetoothGatt session;
    private BluetoothLeScanner scanner;
    private boolean sawNonConnectableWatch;
    private final Runnable scanTimeout = () -> finishProbe(sawNonConnectableWatch
            ? "El Redmi se anunció por BLE sin ofrecer una conexión durante la búsqueda."
            : "El Redmi no anunció su nombre por BLE durante la búsqueda.");

    private final ScanCallback scanCallback = new ScanCallback() {
        @Override
        @SuppressLint("MissingPermission")
        public void onScanResult(int type, ScanResult result) {
            ScanRecord record = result.getScanRecord();
            if (record == null || !matchesWatch(record.getDeviceName())) return;
            main.post(() -> {
                if (scanner == null) return;
                if (!result.isConnectable()) {
                    sawNonConnectableWatch = true;
                    return;
                }
                if (result.getDevice().getBondState() != BluetoothDevice.BOND_BONDED) {
                    finishProbe("Se detectó un Redmi con un anuncio BLE conectable fuera del vínculo existente.");
                    return;
                }
                stopScan();
                log("Redmi encontrado en un anuncio BLE conectable.");
                connect(result.getDevice());
            });
        }

        @Override
        public void onScanFailed(int error) {
            main.post(() -> {
                if (scanner != null) finishProbe("Búsqueda BLE interrumpida. Código Android " + error + ".");
            });
        }
    };

    private final BluetoothGattCallback callback = new BluetoothGattCallback() {
        @Override
        @SuppressLint("MissingPermission")
        public void onConnectionStateChange(BluetoothGatt connection, int status, int state) {
            main.post(() -> {
                if (connection != session) return;
                if (status != BluetoothGatt.GATT_SUCCESS || state == BluetoothProfile.STATE_DISCONNECTED) {
                    finishProbe("La conexión BLE se cerró. Código Android " + status + ".");
                } else if (state == BluetoothProfile.STATE_CONNECTED) {
                    log("Conexión BLE abierta.");
                    if (!connection.discoverServices()) {
                        finishProbe("Android rechazó iniciar el descubrimiento.");
                    }
                }
            });
        }

        @Override
        public void onServicesDiscovered(BluetoothGatt connection, int status) {
            main.post(() -> {
                if (connection != session) return;
                if (status != BluetoothGatt.GATT_SUCCESS) {
                    finishProbe("El descubrimiento devolvió el código Android " + status + ".");
                    return;
                }
                List<BluetoothGattService> services = connection.getServices();
                int characteristics = 0;
                for (BluetoothGattService service : services) {
                    characteristics += service.getCharacteristics().size();
                }
                finishProbe("Descubrimiento completado. Servicios: " + services.size()
                        + ". Características: " + characteristics + ".");
            });
        }
    };

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        int padding = (int) (24 * getResources().getDisplayMetrics().density);
        layout.setPadding(padding, padding, padding, padding);
        TextView title = new TextView(this);
        title.setTextSize(24);
        title.setText("Prueba Bluetooth Redmi");
        layout.addView(title);
        start = new Button(this);
        start.setText("Comprobar conexión BLE");
        start.setOnClickListener(view -> requestOrProbe());
        layout.addView(start);
        search = new Button(this);
        search.setText("Buscar anuncio BLE");
        search.setOnClickListener(view -> requestOrScan());
        layout.addView(search);
        report = new TextView(this);
        report.setTextSize(16);
        layout.addView(report);
        setContentView(layout);
    }

    private void requestOrProbe() {
        if (checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[] { Manifest.permission.BLUETOOTH_CONNECT }, NEARBY_PERMISSION);
            return;
        }
        probeBondedWatch();
    }

    private void requestOrScan() {
        if (checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) != PackageManager.PERMISSION_GRANTED
                || checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[] { Manifest.permission.BLUETOOTH_SCAN,
                    Manifest.permission.BLUETOOTH_CONNECT }, SCAN_PERMISSION);
            return;
        }
        scanForWatch();
    }

    @Override
    public void onRequestPermissionsResult(int request, String[] permissions, int[] grants) {
        super.onRequestPermissionsResult(request, permissions, grants);
        if (request == SCAN_PERMISSION) {
            if (checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED
                    && checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED) {
                scanForWatch();
            } else {
                log("Permiso de dispositivos cercanos pendiente.");
            }
            return;
        }
        if (request != NEARBY_PERMISSION) return;
        if (grants.length > 0 && grants[0] == PackageManager.PERMISSION_GRANTED) {
            probeBondedWatch();
        } else {
            log("Permiso de dispositivos cercanos pendiente.");
        }
    }

    @SuppressLint("MissingPermission")
    private void scanForWatch() {
        report.setText("");
        BluetoothManager manager = getSystemService(BluetoothManager.class);
        BluetoothAdapter adapter = manager == null ? null : manager.getAdapter();
        scanner = adapter == null ? null : adapter.getBluetoothLeScanner();
        if (scanner == null) {
            log("La búsqueda BLE no está disponible.");
            return;
        }
        start.setEnabled(false);
        search.setEnabled(false);
        sawNonConnectableWatch = false;
        log("Buscando el anuncio BLE del Redmi durante 8 segundos.");
        scanner.startScan(null, new ScanSettings.Builder()
                .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(), scanCallback);
        main.postDelayed(scanTimeout, 8_000);
    }

    @SuppressLint("MissingPermission")
    private void stopScan() {
        main.removeCallbacks(scanTimeout);
        if (scanner != null) {
            scanner.stopScan(scanCallback);
            scanner = null;
        }
    }

    private static boolean matchesWatch(String name) {
        return name != null && name.toLowerCase(Locale.ROOT).startsWith("redmi watch 6 active");
    }

    @SuppressLint("MissingPermission")
    private void probeBondedWatch() {
        report.setText("");
        BluetoothManager manager = getSystemService(BluetoothManager.class);
        BluetoothAdapter adapter = manager == null ? null : manager.getAdapter();
        if (adapter == null || !adapter.isEnabled()) {
            log("Bluetooth no está disponible.");
            return;
        }
        BluetoothDevice watch = null;
        for (BluetoothDevice device : adapter.getBondedDevices()) {
            String name = device.getName();
            if (matchesWatch(name)) {
                if (watch != null) {
                    log("Android tiene más de un Redmi Watch 6 Active vinculado.");
                    return;
                }
                watch = device;
            }
        }
        if (watch == null) {
            log("Android no muestra un Redmi Watch 6 Active vinculado.");
            return;
        }
        log("Redmi Watch 6 Active vinculado. Abriendo sesión de consulta.");
        connect(watch);
    }

    @SuppressLint("MissingPermission")
    private void connect(BluetoothDevice watch) {
        start.setEnabled(false);
        search.setEnabled(false);
        session = watch.connectGatt(this, false, callback, BluetoothDevice.TRANSPORT_LE);
        if (session == null) {
            finishProbe("Android no pudo abrir la sesión.");
            return;
        }
        main.postDelayed(timeout, 12_000);
    }

    @SuppressLint("MissingPermission")
    private void finishProbe(String result) {
        main.removeCallbacks(timeout);
        stopScan();
        if (session != null) {
            session.close();
            session = null;
        }
        if (result != null) {
            log(result);
            start.setEnabled(true);
            search.setEnabled(true);
        }
    }

    private void log(String message) {
        report.append(message + "\n");
        Log.i(TAG, message);
    }

    @Override
    protected void onDestroy() {
        finishProbe(null);
        super.onDestroy();
    }
}
