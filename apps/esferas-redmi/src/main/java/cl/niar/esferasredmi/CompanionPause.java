package cl.niar.esferasredmi;

import android.content.ComponentName;
import android.content.Context;
import android.content.ServiceConnection;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Binder;
import android.os.IBinder;
import android.os.Process;
import android.os.RemoteException;
import android.os.UserHandle;

import rikka.shizuku.Shizuku;

import java.io.IOException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

final class CompanionPause {
    private final Context context;
    private final SharedPreferences state;
    private final Shizuku.UserServiceArgs args;
    private final IBinder token = new Binder();

    CompanionPause(Context context) {
        this.context = context.getApplicationContext();
        state = this.context.getSharedPreferences("pausa", Context.MODE_PRIVATE);
        args = new Shizuku.UserServiceArgs(new ComponentName(this.context, PauseService.class))
                .processNameSuffix("pausa").daemon(true).version(BuildConfig.VERSION_CODE);
    }

    static boolean supported() {
        return Process.myUserHandle().equals(UserHandle.getUserHandleForUid(0))
                && Shizuku.pingBinder() && !Shizuku.isPreV11() && Shizuku.getVersion() >= 13;
    }

    boolean pending() {
        return state.contains(PauseService.MI_FITNESS);
    }

    void pause() throws IOException {
        if (pending()) throw new IOException("Restaura las apps de la pausa anterior antes de continuar.");
        int miFitness = originalState(PauseService.MI_FITNESS);
        int notifyApp = originalState(PauseService.NOTIFY);
        if (miFitness == PauseService.LEAVE_ALONE && notifyApp == PauseService.LEAVE_ALONE) return;
        try (Connection connection = open()) {
            if (!state.edit().putInt(PauseService.MI_FITNESS, miFitness)
                    .putInt(PauseService.NOTIFY, notifyApp).commit()) {
                throw new IOException("No se pudo guardar el estado de las apps para restaurarlas.");
            }
            connection.service.pause(token, miFitness, notifyApp);
        } catch (RemoteException | RuntimeException error) {
            throw new IOException("No se pudo pausar Mi Fitness y Notify con Shizuku.", error);
        }
    }

    void restore() throws IOException {
        if (!pending()) return;
        try (Connection connection = open()) {
            connection.service.recover(recoverableState(PauseService.MI_FITNESS), recoverableState(PauseService.NOTIFY));
            if (!state.edit().clear().commit()) {
                throw new IOException("No se pudo cerrar el registro de la pausa.");
            }
            Shizuku.unbindUserService(args, connection, true);
        } catch (RemoteException | RuntimeException error) {
            throw new IOException("Restauración pendiente. Pulsa Restaurar apps con Shizuku activo.", error);
        }
    }

    private int recoverableState(String target) {
        int previous = state.getInt(target, PauseService.LEAVE_ALONE);
        if (previous == PauseService.LEAVE_ALONE) return previous;
        try {
            if (context.getPackageManager().getApplicationEnabledSetting(target)
                    == PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER) return previous;
        } catch (IllegalArgumentException ignored) {
            // The app may have been removed during the pause.
        }
        return PauseService.LEAVE_ALONE;
    }

    private int originalState(String target) {
        PackageManager pm = context.getPackageManager();
        try {
            if (!pm.getApplicationInfo(target, 0).enabled) return PauseService.LEAVE_ALONE;
            int state = pm.getApplicationEnabledSetting(target);
            return state == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
                    || state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED ? state : PauseService.LEAVE_ALONE;
        } catch (PackageManager.NameNotFoundException ignored) {
            return PauseService.LEAVE_ALONE;
        }
    }

    private Connection open() throws IOException {
        if (!supported() || Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
            throw new IOException("Activa y autoriza Shizuku para controlar la pausa de Bluetooth.");
        }
        Connection connection = new Connection();
        try {
            Shizuku.bindUserService(args, connection);
            if (!connection.ready.await(12, TimeUnit.SECONDS) || connection.service == null) {
                throw new IOException("Shizuku no abrió el servicio de pausa.");
            }
            return connection;
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            connection.close();
            throw new IOException("Se interrumpió la conexión a Shizuku.", error);
        } catch (RuntimeException | IOException error) {
            connection.close();
            throw error;
        }
    }

    private final class Connection implements ServiceConnection, AutoCloseable {
        final CountDownLatch ready = new CountDownLatch(1);
        volatile ICompanionPause service;

        @Override
        public void onServiceConnected(ComponentName name, IBinder binder) {
            service = ICompanionPause.Stub.asInterface(binder);
            ready.countDown();
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            service = null;
            ready.countDown();
        }

        @Override
        public void close() {
            try {
                Shizuku.unbindUserService(args, this, false);
            } catch (RuntimeException ignored) {
                // Shizuku can stop while the transfer is running.
            }
        }
    }
}
