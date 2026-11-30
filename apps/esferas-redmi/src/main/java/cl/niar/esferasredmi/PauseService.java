package cl.niar.esferasredmi;

import android.content.Context;
import android.os.IBinder;
import android.os.RemoteException;
import android.os.Binder;

import java.io.File;
import java.io.IOException;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

public final class PauseService extends ICompanionPause.Stub {
    static final String MI_FITNESS = "com.xiaomi.wearable";
    static final String NOTIFY = "com.mc.xiaomi1";
    static final int LEAVE_ALONE = -1;

    private final int appUid;
    private final ScheduledExecutorService timer = Executors.newSingleThreadScheduledExecutor();
    private final IBinder.DeathRecipient onDeath = this::restoreQuietly;
    private IBinder client;
    private ScheduledFuture<?> expiration;
    private int miFitness = LEAVE_ALONE;
    private int notifyApp = LEAVE_ALONE;

    public PauseService(Context context) {
        appUid = context.getApplicationInfo().uid;
    }

    @Override
    public synchronized void pause(IBinder token, int fitnessState, int notifyState) throws RemoteException {
        requireLocalCaller();
        validate(fitnessState, notifyState);
        if (client != null || miFitness != LEAVE_ALONE || notifyApp != LEAVE_ALONE) {
            throw new IllegalStateException("Ya hay una pausa pendiente de restaurar.");
        }
        token.linkToDeath(onDeath, 0);
        client = token;
        expiration = timer.schedule(this::restoreQuietly, 60, TimeUnit.MINUTES);
        try {
            if (fitnessState != LEAVE_ALONE) {
                miFitness = fitnessState;
                runPm("disable-user", MI_FITNESS);
            }
            if (notifyState != LEAVE_ALONE) {
                notifyApp = notifyState;
                runPm("disable-user", NOTIFY);
            }
        } catch (IllegalStateException failure) {
            restoreQuietly();
            throw failure;
        }
    }

    @Override
    public synchronized void recover(int fitnessState, int notifyState) {
        requireLocalCaller();
        validate(fitnessState, notifyState);
        if (client != null) {
            restorePackages();
            return;
        }
        miFitness = fitnessState;
        notifyApp = notifyState;
        restorePackages();
    }

    @Override
    public void destroy() {
        int caller = Binder.getCallingUid();
        if (caller != 0 && caller != 2000 && caller != appUid) throw new SecurityException();
        restoreQuietly();
        timer.shutdownNow();
        System.exit(0);
    }

    private static void validate(int... states) {
        for (int state : states) {
            if (state < LEAVE_ALONE || state > 1) throw new IllegalArgumentException();
        }
    }

    private void requireLocalCaller() {
        if (Binder.getCallingUid() != appUid) throw new SecurityException();
    }

    private synchronized void restoreQuietly() {
        try {
            restorePackages();
        } catch (IllegalStateException ignored) {
            // The app keeps the original states for its recovery button.
        }
    }

    private synchronized void restorePackages() {
        IllegalStateException failure = null;
        if (miFitness != LEAVE_ALONE) {
            try {
                runPm(miFitness == 0 ? "default-state" : "enable", MI_FITNESS);
                miFitness = LEAVE_ALONE;
            } catch (IllegalStateException error) {
                failure = error;
            }
        }
        if (notifyApp != LEAVE_ALONE) {
            try {
                runPm(notifyApp == 0 ? "default-state" : "enable", NOTIFY);
                notifyApp = LEAVE_ALONE;
            } catch (IllegalStateException error) {
                failure = error;
            }
        }
        if (failure != null) throw failure;
        if (expiration != null) expiration.cancel(false);
        if (client != null) {
            client.unlinkToDeath(onDeath, 0);
            client = null;
        }
    }

    private static void runPm(String action, String target) {
        try {
            java.lang.Process process = new ProcessBuilder("/system/bin/pm", action, "--user", "0", target)
                    .redirectErrorStream(true)
                    .redirectOutput(new File("/dev/null"))
                    .start();
            try {
                if (!process.waitFor(8, TimeUnit.SECONDS) || process.exitValue() != 0) {
                    throw new IllegalStateException("Android no pudo cambiar el estado de " + target + ".");
                }
            } finally {
                process.destroy();
            }
        } catch (IOException error) {
            throw new IllegalStateException("Shizuku no pudo ejecutar la pausa de Bluetooth.");
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Se interrumpió el cambio de estado de " + target + ".");
        }
    }
}
