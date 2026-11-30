package cl.niar.esferasredmi.transport;

import java.io.*;
import java.lang.reflect.*;
import java.nio.*;
import java.nio.file.*;
import java.util.Arrays;
import java.util.concurrent.*;

public final class ProtocolFixture {
    public static void main(String[] args) throws Exception {
        Class<?> faceFile = Class.forName("cl.niar.esferasredmi.FaceFile");
        Method parse = faceFile.getDeclaredMethod("parse", byte[].class);
        parse.setAccessible(true);
        byte[] original = Files.readAllBytes(Path.of(args[0]));
        Object parsed = parse.invoke(null, original);
        Field fieldId = faceFile.getDeclaredField("id");
        fieldId.setAccessible(true);
        Field fieldBytes = faceFile.getDeclaredField("bytes");
        fieldBytes.setAccessible(true);
        if (args.length > 1) {
            Method convert = faceFile.getDeclaredMethod("withId", int.class);
            convert.setAccessible(true);
            parsed = convert.invoke(parsed, Integer.parseInt(args[1]));
            check(fieldId.getInt(parse.invoke(null, original)) != fieldId.getInt(parsed),
                    "conversion altered the original ID");
        }
        int resume = args.length > 2 ? Integer.parseInt(args[2]) : 0;
        byte[] face = (byte[]) fieldBytes.get(parsed);
        String faceId = Integer.toString(fieldId.getInt(parsed));
        byte[] mockKey = new byte[16];
        Arrays.fill(mockKey, (byte) 17);
        PipedInputStream phoneIn = new PipedInputStream(16384);
        PipedInputStream watchIn = new PipedInputStream(16384);
        PipedOutputStream phoneOut = new PipedOutputStream(watchIn);
        PipedOutputStream watchOut = new PipedOutputStream(phoneIn);
        ScheduledExecutorService timer = Executors.newSingleThreadScheduledExecutor();
        ExecutorService mock = Executors.newSingleThreadExecutor();
        Future<?> future = mock.submit(() -> watch(new DataInputStream(watchIn), watchOut, face, mockKey, faceId, resume));
        try {
            SppSession session = new SppSession(phoneIn, phoneOut, phoneIn, timer);
            session.start();
            Class<?> installer = Class.forName("cl.niar.esferasredmi.RedmiInstaller");
            Method auth = installer.getDeclaredMethod("authenticate", SppSession.class, byte[].class);
            auth.setAccessible(true);
            auth.invoke(null, session, mockKey);
            Method install = installer.getDeclaredMethod("install", SppSession.class, faceFile,
                    java.util.function.IntConsumer.class);
            install.setAccessible(true);
            int[] progress = {-1};
            check(Boolean.TRUE.equals(install.invoke(null, session, parsed, (java.util.function.IntConsumer) value -> {
                check(value > progress[0], "duplicate or out-of-order progress");
                progress[0] = value;
            })), "not active");
            check(progress[0] == 100, "missing full progress");
            future.get(5, TimeUnit.SECONDS);
            System.out.println("Simulated watch confirmed authentication, all " + face.length
                    + " file bytes, resume at " + resume + " and activation of ID " + faceId + ".");
        } finally {
            phoneOut.close();
            phoneIn.close();
            timer.shutdownNow();
            mock.shutdownNow();
        }
    }

    private static Void watch(DataInputStream input, OutputStream output, byte[] expected, byte[] key,
                              String faceId, int resume) throws Exception {
        byte[] watchNonce = new byte[16];
        Arrays.fill(watchNonce, (byte) 39);
        byte[] phoneNonce = null;
        byte[] clientEncrypt = null;
        byte[] clientDecrypt = null;
        int replySeq = 0;
        int partIndex = 0;
        boolean active = false;
        ByteArrayOutputStream filePayload = new ByteArrayOutputStream();
        for (boolean done = false; !done;) {
            byte[] header = input.readNBytes(8);
            check(header.length == 8, "fixture link closed");
            int length = (header[4] & 255) | ((header[5] & 255) << 8);
            byte[] packet = Arrays.copyOf(header, length + 8);
            input.readFully(packet, 8, length);
            SppV2.Decoded frame = SppV2.decodeOne(packet, 0, packet.length);
            check(frame != null, "bad frame");
            if (frame.type == SppV2.TYPE_ACK) continue;
            if (frame.type == SppV2.TYPE_SESSION) {
                output.write(SppV2.frame(SppV2.TYPE_SESSION, 0, new byte[] {2}));
                output.flush();
                continue;
            }
            output.write(SppV2.ack(frame.seq));
            output.flush();
            byte[] bytes = Arrays.copyOfRange(frame.payload, 2, frame.payload.length);
            if (frame.payload[0] == SppV2.RAW_DATA) {
                var part = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
                int count = Short.toUnsignedInt(part.getShort());
                check(Short.toUnsignedInt(part.getShort()) == ++partIndex, "out-of-order chunk");
                filePayload.write(bytes, 4, bytes.length - 4);
                if (partIndex == count) {
                    byte[] transfer = filePayload.toByteArray();
                    check(transfer[1] == 16, "file type changed");
                    check(ByteBuffer.wrap(transfer).order(ByteOrder.LITTLE_ENDIAN).getInt(18) == expected.length, "file length changed");
                    int crcOffset = transfer.length - 4;
                    check(ByteBuffer.wrap(transfer).order(ByteOrder.LITTLE_ENDIAN).getInt(crcOffset)
                            == (int) XiaomiCrypto.crc32(transfer, crcOffset), "incorrect CRC");
                    check(Arrays.equals(Arrays.copyOfRange(expected, resume, expected.length), Arrays.copyOfRange(transfer, 22, crcOffset)), "original face mutated");
                    XiaomiCrypto.SessionKeys resultKeys = new XiaomiCrypto.SessionKeys();
                    System.arraycopy(clientDecrypt, 0, resultKeys.encKey, 0, 16);
                    byte[] finish = Proto.command(4, 5, null, new Proto.Writer().msg(7,
                            new Proto.Writer().string(1, faceId).u32(2, 3)).build(), null);
                    output.write(SppV2.frame(SppV2.TYPE_DATA, replySeq++ & 255,
                            SppV2.dataPayload(SppV2.RAW_PROTOBUF, finish, resultKeys)));
                    output.flush();
                }
                continue;
            }
            boolean encrypted = frame.payload[1] == SppV2.OP_ENCRYPTED;
            var command = Proto.parseCommand(encrypted ? XiaomiCrypto.ctrCrypt(clientEncrypt, bytes) : bytes);
            byte[] reply;
            if (command.type == 1 && command.subtype == 26) {
                byte[] challenge = Proto.first(Proto.parse(command.auth), 30).bytes;
                phoneNonce = Proto.first(Proto.parse(challenge), 1).bytes;
                byte[] derivation = XiaomiCrypto.computeStep3(key, phoneNonce, watchNonce);
                clientDecrypt = Arrays.copyOfRange(derivation, 0, 16);
                clientEncrypt = Arrays.copyOfRange(derivation, 16, 32);
                byte[] confirm = XiaomiCrypto.hmacSha256(clientDecrypt, ByteBuffer.allocate(32).put(watchNonce).put(phoneNonce).array());
                reply = Proto.command(1, 26, new Proto.Writer().msg(31,
                        new Proto.Writer().bytes(1, watchNonce).bytes(2, confirm)).build(), null, null);
            } else if (command.type == 1 && command.subtype == 27) {
                byte[] confirmation = Proto.first(Proto.parse(command.auth), 32).bytes;
                check(Arrays.equals(Proto.first(Proto.parse(confirmation), 1).bytes,
                        XiaomiCrypto.hmacSha256(clientEncrypt, ByteBuffer.allocate(32).put(phoneNonce).put(watchNonce).array())), "auth confirmation invalid");
                reply = Proto.command(1, 27, new Proto.Writer().msg(33, new Proto.Writer().u32(1, 1)).build(), null, null);
            } else if (command.type == 4 && command.subtype == 0) {
                var list = new Proto.Writer().msg(1, new Proto.Writer().string(1, "10245"));
                if (partIndex > 0) list.msg(1, new Proto.Writer().string(1, faceId).u32(3, active ? 1 : 0));
                reply = Proto.command(4, 0, null, new Proto.Writer().msg(1, list).build(), null);
                done = active;
            } else if (command.type == 4 && command.subtype == 4) {
                var request = Proto.parse(Proto.first(Proto.parse(command.watchface), 6).bytes);
                check(Arrays.equals(Proto.first(request, 1).bytes, faceId.getBytes())
                        && Proto.first(request, 2).varint == expected.length, "incorrect install ID or length");
                reply = Proto.command(4, 4, null, new Proto.Writer().u32(5, 0).build(), null);
            } else if (command.type == 22 && command.subtype == 0) {
                reply = Proto.command(22, 0, null, null, new Proto.Writer().msg(2,
                        new Proto.Writer().bytes(1, XiaomiCrypto.md5(expected)).u32(2, 0).u32(4, resume).u32(5, 4096)).build());
            } else if (command.type == 4 && command.subtype == 1) {
                active = true;
                continue;
            } else {
                throw new AssertionError("Unexpected command " + command.type + "/" + command.subtype);
            }
            XiaomiCrypto.SessionKeys responseKeys = null;
            if (encrypted) {
                responseKeys = new XiaomiCrypto.SessionKeys();
                System.arraycopy(clientDecrypt, 0, responseKeys.encKey, 0, 16);
            }
            output.write(SppV2.frame(SppV2.TYPE_DATA, replySeq++ & 255,
                    SppV2.dataPayload(SppV2.RAW_PROTOBUF, reply, responseKeys)));
            output.flush();
            if (done) {
                check(input.readNBytes(8).length == 8, "missing final ACK");
            }
        }
        return null;
    }

    private static void check(boolean valid, String diagnostic) {
        if (!valid) throw new AssertionError(diagnostic);
    }
}
