// SPDX-License-Identifier: AGPL-3.0-only
package cl.niar.esferasredmi;

import android.os.Build;
import android.util.Base64;

import cl.niar.esferasredmi.transport.Proto;
import cl.niar.esferasredmi.transport.SppSession;
import cl.niar.esferasredmi.transport.XiaomiCrypto;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.List;
import java.util.Locale;
import java.util.zip.CRC32;
import java.util.function.IntConsumer;

final class RedmiInstaller {
    private static final int ACCOUNT = 1;
    private static final int WATCHFACE = 4;
    private static final int DATA_UPLOAD = 22;
    private static final int AUTH_NONCE = 26;
    private static final int AUTH_CONFIRM = 27;
    private static final int LIST = 0;
    private static final int SELECT = 1;
    private static final int INSTALL = 4;
    private static final int INSTALL_RESULT = 5;
    private static final int START_UPLOAD = 0;
    private static final int TYPE_WATCHFACE = 16;
    // Catalog package downloaded by Mi Fitness for the REDMI Watch 6 Active.
    private static final String CAPYBARA_ID = "10245";
    static final int CAPYBARA_SIZE = 372064;
    static final String CONTROL_FILE = "Capybara-control.face";
    private static final byte[] CAPYBARA_MD5 = {
        0x65, 0x70, (byte) 0xf0, 0x26, (byte) 0xd9, 0x2f, 0x6d, 0x6b,
        0x18, 0x31, 0x33, (byte) 0xa5, 0x3c, 0x31, (byte) 0xea, 0x78
    };

    private RedmiInstaller() {}

    static Proto.DeviceVerify challenge(SppSession session, byte[] phoneNonce) throws IOException {
        session.sendCommand(Proto.command(ACCOUNT, AUTH_NONCE, Proto.appVerify(phoneNonce, ""), null, null), true);
        Proto.Command reply = session.waitFor(ACCOUNT, AUTH_NONCE);
        Proto.DeviceVerify challenge = Proto.parseDeviceVerify(reply.auth);
        if (challenge == null || challenge.nonce == null || challenge.nonce.length != 16
                || challenge.hmac == null || challenge.hmac.length != 32) {
            throw new IOException("El Redmi no confirmó el protocolo de autenticación compatible.");
        }
        return challenge;
    }

    static void authenticate(SppSession session, byte[] secret) throws IOException {
        byte[] phoneNonce = XiaomiCrypto.randomNonce();
        Proto.DeviceVerify challenge = challenge(session, phoneNonce);
        XiaomiCrypto.SessionKeys keys;
        try {
            keys = XiaomiCrypto.derive(secret, phoneNonce, challenge.nonce, challenge.hmac);
        } catch (SecurityException rejected) {
            throw new IOException("La clave de este reloj no coincide. Revisa la clave de vinculación.");
        }
        byte[] nonces = ByteBuffer.allocate(32).put(phoneNonce).put(challenge.nonce).array();
        String country = Locale.getDefault().getCountry();
        byte[] info = Proto.companionDevice(Build.VERSION.SDK_INT, Build.MODEL, country.isEmpty() ? "US" : country);
        byte[] confirmation = Proto.appConfirm(XiaomiCrypto.hmacSha256(keys.encKey, nonces),
                XiaomiCrypto.encryptV1(keys.encKey, keys.encNonce, 0, info));
        session.setKeys(keys);
        session.sendCommand(Proto.command(ACCOUNT, AUTH_CONFIRM, confirmation, null, null), true);
        Proto.Command reply = session.waitFor(ACCOUNT, AUTH_CONFIRM);
        if (reply.hasStatus && reply.status != 0 || Boolean.FALSE.equals(Proto.parseDeviceConfirm(reply.auth))) {
            throw new IOException("El reloj rechazó la autenticación.");
        }
    }

    static boolean install(SppSession session, FaceFile face, IntConsumer progress) throws IOException {
        if (!FaceFile.installable(face.id)) {
            throw new IOException("Convierte la esfera a un ID entre 10000 y 11002 antes de instalar.");
        }
        String id = Integer.toString(face.id);
        byte[] file = face.bytes;
        if (findFace(listFaces(session), id) != null) {
            throw new IOException("El reloj ya tiene una esfera con el mismo ID. Se conservó su copia.");
        }
        Proto.InstallReply ready = prepareInstall(session, id, file.length);
        if (ready == null) {
            throw new IOException("El reloj no confirmó la preparación de la esfera.");
        }
        if (ready.status == 6) {
            throw new IOException("El reloj rechazó este paquete local (código 6). No se envió el archivo.");
        }
        if (ready.status != 0) {
            throw new IOException("El reloj rechazó la preparación de la esfera (código " + ready.status + ").");
        }
        if (ready.massChannel != null && ready.massChannel > 0) {
            throw new IOException("El reloj aceptó la preparación y pidió el canal de archivos de Mi Fitness. Transferencia pendiente.");
        }

        transferFile(session, file, XiaomiCrypto.md5(file), progress);

        Proto.InstallFinish finish = Proto.parseInstallFinish(session.waitFor(WATCHFACE, INSTALL_RESULT).watchface);
        if (finish == null || !id.equals(finish.id)) {
            throw new IOException("El resultado del reloj corresponde a un ID distinto de la esfera enviada.");
        }
        if (finish.status != 2 && finish.status != 3) {
            throw new IOException("El reloj rechazó la esfera después del envío (código " + finish.status + ").");
        }

        Proto.FaceInfo added = null;
        for (int attempt = 0; attempt < 3 && added == null; attempt++) {
            added = findFace(listFaces(session), id);
        }
        if (added == null) {
            throw new IOException("Se enviaron los datos. El reloj no confirmó que la esfera quedara instalada.");
        }
        if (added.active) {
            return true;
        }
        try {
            session.sendCommand(Proto.command(WATCHFACE, SELECT, null, Proto.watchfaceId(id), null), false);
            Proto.FaceInfo activated = findFace(listFaces(session), id);
            return activated != null && activated.active;
        } catch (IOException error) {
            return false;
        }
    }

    static boolean isCatalogBinary(byte[] file) {
        if (file.length != CAPYBARA_SIZE) return false;
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(file);
            byte[] expected = Base64.decode("c+lcbPxMspj1HPWQDbs0dXWbWl5CfV8OClkZh0J1CCg=", Base64.DEFAULT);
            return MessageDigest.isEqual(digest, expected);
        } catch (NoSuchAlgorithmException unavailable) {
            return false;
        }
    }

    static String transferCatalogFace(SppSession session, byte[] file, IntConsumer progress) throws IOException {
        if (!isCatalogBinary(file)) {
            throw new IOException("El archivo de Capybara no coincide con el original del catálogo.");
        }
        String previous = null;
        for (Proto.FaceInfo face : listFaces(session)) {
            if (face.active) previous = face.id;
        }
        Proto.InstallReply ready = prepareInstall(session, CAPYBARA_ID, file.length);
        if (ready == null || ready.status != 0 || (ready.massChannel != null && ready.massChannel != 0)) {
            throw new IOException("El reloj no preparó la transferencia clásica de Capybara.");
        }
        int bytesSent = transferFile(session, file, CAPYBARA_MD5, progress);
        Proto.InstallFinish finish;
        try {
            finish = Proto.parseInstallFinish(session.waitFor(WATCHFACE, INSTALL_RESULT).watchface);
        } catch (IOException error) {
            throw new IOException("El envío terminó. El reloj no confirmó la nueva instalación de Capybara.", error);
        }
        if (finish == null || !CAPYBARA_ID.equals(finish.id)) {
            throw new IOException("El reloj devolvió una confirmación que no corresponde a Capybara.");
        }
        if (finish.status != 2 && finish.status != 3) {
            throw new IOException("El reloj rechazó la instalación de Capybara después del envío (código " + finish.status + ").");
        }
        String confirmed = "Capybara instalada (código " + finish.status + "). Bytes enviados: " + bytesSent + ".";
        if (finish.status == 3 && previous != null && !CAPYBARA_ID.equals(previous)) {
            try {
                session.sendCommand(Proto.command(WATCHFACE, SELECT, null, Proto.watchfaceId(previous), null), false);
                Proto.FaceInfo restored = findFace(listFaces(session), previous);
                if (restored != null && restored.active) {
                    return confirmed + " Se restauró la esfera anterior.";
                }
            } catch (IOException ignored) {
                // The already confirmed installation is independent of restoring the selection.
            }
            return confirmed + " Selección de la esfera anterior pendiente.";
        }
        return confirmed;
    }

    private static int transferFile(SppSession session, byte[] file, byte[] digest, IntConsumer progress) throws IOException {
        byte[] request = Proto.dataUploadRequest(TYPE_WATCHFACE, digest, file.length);
        session.sendCommand(Proto.command(DATA_UPLOAD, START_UPLOAD, null, null, request), false);
        Proto.UploadAck ack = Proto.parseUploadAck(session.waitFor(DATA_UPLOAD, START_UPLOAD).dataUpload);
        if (ack == null || ack.errno != 0 || ack.resumePosition < 0 || ack.resumePosition > file.length
                || (ack.digest != null && !MessageDigest.isEqual(digest, ack.digest))) {
            throw new IOException("El reloj rechazó la transferencia o devolvió datos incompatibles.");
        }
        long chunk = ack.hasChunkSize ? ack.chunkSize : 2048;
        if (chunk <= 4 || chunk > 60_000) {
            throw new IOException("El reloj solicitó un tamaño de bloque incompatible.");
        }
        upload(session, file, digest, (int) ack.resumePosition, (int) chunk - 4, progress);
        return file.length - (int) ack.resumePosition;
    }

    static CatalogResult checkCatalogFace(SppSession session) throws IOException {
        boolean alreadyInstalled = findFace(listFaces(session), CAPYBARA_ID) != null;
        Proto.InstallReply reply = prepareInstall(session, CAPYBARA_ID, CAPYBARA_SIZE);
        if (reply == null) {
            throw new IOException("El reloj no devolvió un estado de preparación para Capybara.");
        }
        String transfer = "";
        if (reply.status == 0 && (reply.massChannel == null || reply.massChannel == 0)) {
            byte[] request = Proto.dataUploadRequest(TYPE_WATCHFACE, CAPYBARA_MD5, CAPYBARA_SIZE);
            try {
                session.sendCommand(Proto.command(DATA_UPLOAD, START_UPLOAD, null, null, request), false);
                Proto.Command ack = session.waitFor(DATA_UPLOAD, START_UPLOAD);
                Proto.UploadAck accepted = Proto.parseUploadAck(ack.dataUpload);
                transfer = accepted == null ? "Respuesta sin datos de transferencia."
                        : "Canal clásico devolvió el código " + accepted.errno + ".";
            } catch (IOException interrupted) {
                transfer = "El canal clásico no confirmó la transferencia.";
            }
        } else if (reply.massChannel != null && reply.massChannel > 0) {
            transfer = "El reloj indicó un canal de archivos de Mi Fitness.";
        }
        return new CatalogResult(alreadyInstalled, reply.status, transfer);
    }

    private static Proto.InstallReply prepareInstall(SppSession session, String id, int size) throws IOException {
        session.sendCommand(Proto.command(WATCHFACE, INSTALL, null, Proto.watchfaceInstallStart(id, size), null), false);
        return Proto.parseInstallStatus(session.waitFor(WATCHFACE, INSTALL).watchface);
    }

    static final class CatalogResult {
        final boolean installed;
        final long status;
        final String transfer;

        CatalogResult(boolean installed, long status, String transfer) {
            this.installed = installed;
            this.status = status;
            this.transfer = transfer;
        }
    }

    private static void upload(SppSession session, byte[] file, byte[] digest, int resume, int partSize,
                               IntConsumer progress) throws IOException {
        byte[] header = ByteBuffer.allocate(22).order(ByteOrder.LITTLE_ENDIAN)
                .put((byte) 0).put((byte) TYPE_WATCHFACE).put(digest).putInt(file.length).array();
        CRC32 checksum = new CRC32();
        checksum.update(header);
        checksum.update(file, resume, file.length - resume);
        byte[] trailer = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN)
                .putInt((int) checksum.getValue()).array();
        int fileEnd = header.length + file.length - resume;
        int length = fileEnd + trailer.length;
        int total = (length + partSize - 1) / partSize;
        if (total > 65_535) {
            throw new IOException("El tamaño de bloque requiere demasiados paquetes.");
        }
        ByteBuffer block = ByteBuffer.allocate(4 + partSize).order(ByteOrder.LITTLE_ENDIAN);
        int lastPercent = -1;
        for (int part = 0; part < total; part++) {
            int start = part * partSize;
            int end = Math.min(start + partSize, length);
            block.clear();
            block.putShort((short) total).putShort((short) (part + 1));
            int cursor = start;
            if (cursor < header.length) {
                int count = Math.min(header.length, end) - cursor;
                block.put(header, cursor, count);
                cursor += count;
            }
            if (cursor < fileEnd && cursor < end) {
                int count = Math.min(fileEnd, end) - cursor;
                block.put(file, resume + cursor - header.length, count);
                cursor += count;
            }
            if (cursor < end) {
                block.put(trailer, cursor - fileEnd, end - cursor);
            }
            session.sendChunk(block.array(), block.position());
            int percent = (part + 1) * 100 / total;
            if (percent != lastPercent) {
                progress.accept(percent);
                lastPercent = percent;
            }
        }
    }

    private static List<Proto.FaceInfo> listFaces(SppSession session) throws IOException {
        session.sendCommand(Proto.command(WATCHFACE, LIST, null, null, null), false);
        byte[] body = session.waitFor(WATCHFACE, LIST).watchface;
        if (body == null || Proto.first(Proto.parse(body), 1) == null) {
            throw new IOException("El reloj no devolvió su lista de esferas.");
        }
        return Proto.parseFaceList(body);
    }

    private static Proto.FaceInfo findFace(List<Proto.FaceInfo> faces, String id) {
        for (Proto.FaceInfo face : faces) {
            if (id.equals(face.id)) {
                return face;
            }
        }
        return null;
    }
}
