// SPDX-License-Identifier: AGPL-3.0-only
package cl.niar.esferasredmi.transport;

import android.bluetooth.BluetoothSocket;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

public final class SppSession {
    private static final int SESSION_START_RESPONSE = 2;
    private static final int VERSION_AND_SESSION_TIMEOUT = 12;
    private static final int COMMAND_TIMEOUT = 15;
    private static final int CHUNK_TIMEOUT = 6;
    private static final int MAX_PENDING = 32;

    private interface Request<T> {
        T run() throws IOException;
    }

    private final java.io.Closeable connection;
    private final ScheduledExecutorService timer;
    private final DataInputStream input;
    private final OutputStream output;
    private final ArrayDeque<Proto.Command> pending = new ArrayDeque<>();
    private int sequence;
    private int lastIncomingSequence = -1;
    private XiaomiCrypto.SessionKeys keys;

    public SppSession(BluetoothSocket socket, ScheduledExecutorService timer) throws IOException {
        this(socket.getInputStream(), socket.getOutputStream(), socket, timer);
    }

    SppSession(InputStream input, OutputStream output, java.io.Closeable connection,
               ScheduledExecutorService timer) {
        this.connection = connection;
        this.timer = timer;
        this.input = new DataInputStream(new BufferedInputStream(input, 8192));
        this.output = output;
    }

    public void start() throws IOException {
        within(VERSION_AND_SESSION_TIMEOUT, () -> {
            write(SppV2.sessionStartRequest(0));
            while (true) {
                SppV2.Decoded reply = readFrame();
                if (reply.type == SppV2.TYPE_SESSION && reply.payload.length > 0
                        && reply.payload[0] == SESSION_START_RESPONSE) {
                    return null;
                }
            }
        });
    }

    public void setKeys(XiaomiCrypto.SessionKeys keys) {
        this.keys = keys;
    }

    public void sendCommand(byte[] protobuf, boolean auth) throws IOException {
        if (!auth && keys == null) {
            throw new IOException("Falta autenticar la sesión Bluetooth.");
        }
        send(SppV2.RAW_PROTOBUF, protobuf, auth ? null : keys, COMMAND_TIMEOUT);
    }

    public void sendChunk(byte[] bytes, int length) throws IOException {
        if (keys == null) {
            throw new IOException("Falta autenticar la sesión Bluetooth.");
        }
        sendFrame(SppV2.chunkFrame(sequence, bytes, length), CHUNK_TIMEOUT);
    }

    private void send(int channel, byte[] body, XiaomiCrypto.SessionKeys encryption, int seconds) throws IOException {
        byte[] payload = SppV2.dataPayload(channel, body, encryption);
        sendFrame(SppV2.frame(SppV2.TYPE_DATA, sequence, payload), seconds);
    }

    private void sendFrame(byte[] frame, int seconds) throws IOException {
        within(seconds, () -> {
            write(frame);
            while (true) {
                SppV2.Decoded reply = readFrame();
                if (reply.type == SppV2.TYPE_ACK && reply.seq == sequence) {
                    sequence = (sequence + 1) & 255;
                    return null;
                }
                if (reply.type == SppV2.TYPE_NACK && reply.seq == sequence) {
                    throw new IOException("El reloj rechazó un paquete de la sesión Bluetooth.");
                }
                accept(reply);
            }
        });
    }

    public Proto.Command waitFor(int type, int subtype) throws IOException {
        return within(COMMAND_TIMEOUT, () -> {
            while (true) {
                Proto.Command command = pending.pollFirst();
                if (command == null) {
                    accept(readFrame());
                } else if (command.type == type && command.subtype == subtype) {
                    return command;
                }
            }
        });
    }

    private void accept(SppV2.Decoded frame) throws IOException {
        if (frame.type != SppV2.TYPE_DATA || frame.payload.length < 2) {
            return;
        }
        write(SppV2.ack(frame.seq));
        if (lastIncomingSequence == frame.seq) {
            return;
        }
        lastIncomingSequence = frame.seq;
        if ((frame.payload[0] & 0xf) != SppV2.RAW_PROTOBUF) {
            return;
        }
        int mode = frame.payload[1] & 255;
        byte[] body = Arrays.copyOfRange(frame.payload, 2, frame.payload.length);
        if (mode == SppV2.OP_ENCRYPTED && keys != null) {
            body = XiaomiCrypto.ctrCrypt(keys.decKey, body);
        } else if (mode != SppV2.OP_PLAIN) {
            return;
        }
        Proto.Command command;
        try {
            command = Proto.parseCommand(body);
        } catch (IllegalArgumentException | java.nio.BufferUnderflowException invalid) {
            return;
        }
        if (mode == SppV2.OP_PLAIN && command.type != 1) {
            return;
        }
        if (pending.size() == MAX_PENDING) {
            pending.removeFirst();
        }
        pending.addLast(command);
    }

    private SppV2.Decoded readFrame() throws IOException {
        int prefix = 0;
        while (true) {
            prefix = ((prefix << 8) | input.readUnsignedByte()) & 0xffff;
            if (prefix != 0xa5a5) {
                continue;
            }
            byte[] header = new byte[8];
            header[0] = (byte) 0xa5;
            header[1] = (byte) 0xa5;
            input.readFully(header, 2, 6);
            int length = (header[4] & 255) | ((header[5] & 255) << 8);
            byte[] record = Arrays.copyOf(header, 8 + length);
            input.readFully(record, 8, length);
            SppV2.Decoded decoded = SppV2.decodeOne(record, 0, record.length);
            if (decoded != null) {
                return decoded;
            }
            prefix = 0;
        }
    }

    private void write(byte[] bytes) throws IOException {
        output.write(bytes);
        output.flush();
    }

    private <T> T within(int seconds, Request<T> action) throws IOException {
        ScheduledFuture<?> timeout = timer.schedule(() -> {
            try {
                connection.close();
            } catch (IOException ignored) {
            }
        }, seconds, TimeUnit.SECONDS);
        try {
            return action.run();
        } finally {
            timeout.cancel(false);
        }
    }
}
