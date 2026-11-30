package cl.niar.esferasredmi;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.util.Arrays;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

final class LinkKeyStore {
    private static final String ANDROID = "AndroidKeyStore";
    private static final String ALIAS = "esferas-redmi-vinculo";
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final String RECORD = "encrypted";
    private static final String WATCH = "watch";
    private static final int IV_LENGTH = 12;
    private final SharedPreferences preferences;

    LinkKeyStore(Context context) {
        preferences = context.getSharedPreferences("vinculo", Context.MODE_PRIVATE);
    }

    boolean hasKey() {
        return preferences.contains(RECORD);
    }

    void save(String address, byte[] key) throws IOException {
        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, getKey(true));
            cipher.updateAAD(address.getBytes(StandardCharsets.US_ASCII));
            byte[] encrypted = cipher.doFinal(key);
            byte[] record = Arrays.copyOf(cipher.getIV(), IV_LENGTH + encrypted.length);
            System.arraycopy(encrypted, 0, record, IV_LENGTH, encrypted.length);
            if (!preferences.edit().putString(WATCH, address)
                    .putString(RECORD, Base64.encodeToString(record, Base64.NO_WRAP)).commit()) {
                throw new IOException("No se pudo guardar la clave en este teléfono.");
            }
        } catch (GeneralSecurityException error) {
            throw new IOException("No se pudo proteger la clave con Android Keystore.", error);
        }
    }

    byte[] read(String address) throws IOException {
        String stored = preferences.getString(RECORD, null);
        if (stored == null) return null;
        if (!address.equals(preferences.getString(WATCH, null))) {
            throw new IOException("La clave guardada pertenece a otro reloj. Importa o guarda la del Redmi vinculado.");
        }
        try {
            byte[] record = Base64.decode(stored, Base64.NO_WRAP);
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, getKey(false), new GCMParameterSpec(128, record, 0, IV_LENGTH));
            cipher.updateAAD(address.getBytes(StandardCharsets.US_ASCII));
            return cipher.doFinal(record, IV_LENGTH, record.length - IV_LENGTH);
        } catch (GeneralSecurityException | IllegalArgumentException error) {
            throw new IOException("La clave guardada no se pudo abrir. Vuelve a guardarla.", error);
        }
    }

    void forget() throws IOException {
        if (!preferences.edit().clear().commit()) {
            throw new IOException("No se pudo eliminar la clave guardada.");
        }
    }

    private static SecretKey getKey(boolean create) throws GeneralSecurityException, IOException {
        KeyStore store = KeyStore.getInstance(ANDROID);
        store.load(null);
        SecretKey key = (SecretKey) store.getKey(ALIAS, null);
        if (key != null) return key;
        if (!create) throw new GeneralSecurityException("Keystore key missing");
        KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID);
        generator.init(new KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setKeySize(256).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
        return generator.generateKey();
    }
}
