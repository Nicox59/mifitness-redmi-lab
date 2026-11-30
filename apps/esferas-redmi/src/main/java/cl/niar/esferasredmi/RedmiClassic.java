package cl.niar.esferasredmi;

import android.Manifest;
import android.annotation.SuppressLint;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothSocket;
import android.content.Context;
import android.content.pm.PackageManager;

import cl.niar.esferasredmi.transport.SppSession;
import cl.niar.esferasredmi.transport.XiaomiCrypto;

import java.io.DataInputStream;
import java.io.IOException;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.IntConsumer;

final class RedmiClassic {
    private static final UUID SERIAL_PORT = UUID.fromString("00001101-0000-1000-8000-00805f9b34fb");
    // Xiaomi SPP v1 version request, as documented by the Gadgetbridge implementation.
    private static final byte[] VERSION_REQUEST = {
        (byte) 0xba, (byte) 0xdc, (byte) 0xfe, 0, (byte) 0xc0, 3, 0, 0, 0, 0, (byte) 0xef
    };

    private RedmiClassic() {}

    private interface SessionAction<T> {
        T run(SppSession session, int version) throws IOException;
    }

    @SuppressLint("MissingPermission")
    static BluetoothDevice pairedWatch(Context context) throws IOException {
        if (context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            throw new IOException(context.getString(R.string.bluetooth_permission));
        }
        BluetoothManager manager = context.getSystemService(BluetoothManager.class);
        BluetoothAdapter adapter = manager == null ? null : manager.getAdapter();
        if (adapter == null || !adapter.isEnabled()) {
            throw new IOException(context.getString(R.string.bluetooth_unavailable));
        }
        BluetoothDevice result = null;
        for (BluetoothDevice device : adapter.getBondedDevices()) {
            String name = device.getName();
            if (name == null || !name.toLowerCase(Locale.ROOT).startsWith("redmi watch 6 active")) {
                continue;
            }
            if (result != null) {
                throw new IOException(context.getString(R.string.bluetooth_multiple));
            }
            result = device;
        }
        if (result == null) {
            throw new IOException(context.getString(R.string.bluetooth_unpaired));
        }
        return result;
    }

    static int checkVersion(Context context) throws IOException {
        return withSession(context, (session, version) -> {
            try {
                RedmiInstaller.challenge(session, XiaomiCrypto.randomNonce());
                return version;
            } catch (IOException error) {
                throw new IOException(context.getString(R.string.bluetooth_auth_unsupported, version), error);
            }
        });
    }

    static boolean install(Context context, FaceFile face, byte[] key, IntConsumer progress) throws IOException {
        for (int attempt = 1; ; attempt++) {
            try {
                return withSession(context, (session, version) -> {
                    RedmiInstaller.authenticate(session, key);
                    return RedmiInstaller.install(session, face, progress);
                });
            } catch (LinkOpenException error) {
                if (attempt == 3) throw error;
                try {
                    Thread.sleep(1000);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw error;
                }
            }
        }
    }

    private static final class LinkOpenException extends IOException {
        LinkOpenException(String message, IOException cause) {
            super(message, cause);
        }
    }

    static RedmiInstaller.CatalogResult checkCatalogFace(Context context, byte[] key) throws IOException {
        return withSession(context, (session, version) -> {
            RedmiInstaller.authenticate(session, key);
            return RedmiInstaller.checkCatalogFace(session);
        });
    }

    static String transferCatalogFace(Context context, byte[] file, byte[] key, IntConsumer progress) throws IOException {
        return withSession(context, (session, version) -> {
            RedmiInstaller.authenticate(session, key);
            return RedmiInstaller.transferCatalogFace(session, file, progress);
        });
    }

    @SuppressLint("MissingPermission")
    private static <T> T withSession(Context context, SessionAction<T> action) throws IOException {
        BluetoothDevice device = pairedWatch(context);
        ScheduledExecutorService timer = Executors.newSingleThreadScheduledExecutor();
        try (BluetoothSocket socket = device.createRfcommSocketToServiceRecord(SERIAL_PORT)) {
            ScheduledFuture<?> timeout = timer.schedule(() -> close(socket), 12, TimeUnit.SECONDS);
            int version;
            try {
                socket.connect();
            } catch (IOException error) {
                throw new LinkOpenException(context.getString(R.string.bluetooth_connect_error), error);
            }
            try {
                socket.getOutputStream().write(VERSION_REQUEST);
                socket.getOutputStream().flush();
                version = readVersion(new DataInputStream(socket.getInputStream()));
            } catch (IOException error) {
                throw new IOException(context.getString(R.string.bluetooth_no_reply), error);
            } finally {
                timeout.cancel(false);
            }
            if (version < 2) {
                throw new IOException(context.getString(R.string.bluetooth_auth_unsupported, version));
            }
            SppSession session = new SppSession(socket, timer);
            try {
                session.start();
            } catch (IOException error) {
                throw new IOException(context.getString(R.string.bluetooth_session_error, version), error);
            }
            return action.run(session, version);
        } finally {
            timer.shutdownNow();
        }
    }

    static int readVersion(DataInputStream input) throws IOException {
        int prefix = 0;
        for (int frame = 0; frame < 4096; frame++) {
            prefix = ((prefix << 8) | input.readUnsignedByte()) & 0xffffff;
            if (prefix != 0xbadcfe) {
                continue;
            }
            int channel = input.readUnsignedByte() & 15;
            input.readUnsignedByte();
            int size = input.readUnsignedByte() | (input.readUnsignedByte() << 8);
            if (size < 3 || size > 4096) {
                throw new IOException("Invalid SPP frame length");
            }
            byte[] body = new byte[size];
            input.readFully(body);
            int end = input.readUnsignedByte();
            if (channel == 0 && size > 3 && end == 0xef && body[3] != 0) {
                return body[3] & 255;
            }
            prefix = 0;
        }
        throw new IOException("SPP version not reported");
    }

    private static void close(BluetoothSocket socket) {
        try {
            socket.close();
        } catch (IOException ignored) {
        }
    }
}
