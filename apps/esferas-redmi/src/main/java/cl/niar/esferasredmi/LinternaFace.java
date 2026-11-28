package cl.niar.esferasredmi;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.zip.CRC32;

final class LinternaFace {
    static final int ID = 10934;
    static final String FILE_NAME = "Linterna-Verde.face";
    static final String MIME_TYPE = "application/octet-stream";

    private static final int HEADER_SIZE = 36;
    private static final int ENTRY_SIZE = 44;
    private static final int ENTRY_COUNT = 48;
    private static final int RESOURCE_HEADER_SIZE = 64;
    private static final int LQSW = 0x7773716c;
    private static final int WFXM = 0x6d786677;

    private LinternaFace() {}

    static void verify(byte[] bytes) throws IOException {
        int payloadStart = HEADER_SIZE + ENTRY_COUNT * ENTRY_SIZE;
        check(bytes.length >= payloadStart);
        ByteBuffer binary = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
        check(binary.getInt(0) == LQSW && binary.getInt(4) == 7);
        check(binary.getInt(8) == ID && binary.getInt(12) == bytes.length - HEADER_SIZE);
        check(binary.getInt(16) == ENTRY_COUNT);

        byte[] resourceName = ".//resource.bin".getBytes(StandardCharsets.US_ASCII);
        byte[] resourceId = Integer.toString(ID).getBytes(StandardCharsets.US_ASCII);
        CRC32 checksum = new CRC32();
        int cursor = payloadStart;
        boolean foundResource = false;
        for (int index = 0; index < ENTRY_COUNT; index++) {
            int entry = HEADER_SIZE + index * ENTRY_SIZE;
            int offset = binary.getInt(entry + 32);
            int length = binary.getInt(entry + 36);
            check(offset == cursor && length >= 0 && length <= bytes.length - cursor);
            checksum.reset();
            checksum.update(bytes, offset, length);
            check((int) checksum.getValue() == binary.getInt(entry + 40));
            if (matches(bytes, entry, resourceName)) {
                check(!foundResource && length >= RESOURCE_HEADER_SIZE);
                check(binary.getInt(offset) == WFXM && matches(bytes, offset + 8, resourceId));
                foundResource = true;
            }
            cursor += length;
        }
        check(foundResource && cursor == bytes.length);
    }

    private static boolean matches(byte[] bytes, int offset, byte[] value) {
        for (int index = 0; index < value.length; index++) {
            if (bytes[offset + index] != value[index]) {
                return false;
            }
        }
        return bytes[offset + value.length] == 0;
    }

    private static void check(boolean valid) throws IOException {
        if (!valid) {
            throw new IOException("Linterna Verde file failed validation");
        }
    }
}
