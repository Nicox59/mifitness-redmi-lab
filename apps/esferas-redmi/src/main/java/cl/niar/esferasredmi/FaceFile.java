package cl.niar.esferasredmi;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.zip.CRC32;

final class FaceFile {
    static final int MIN_ID = 10000;
    static final int MAX_ID = 11002;
    static final int MAX_BYTES = 0x258000;
    private static final int HEADER = 36;
    private static final int ENTRY = 44;
    private static final int RESOURCE_HEADER = 64;
    private static final byte[] RESOURCE_NAME = ".//resource.bin".getBytes(StandardCharsets.US_ASCII);

    final byte[] bytes;
    final int id;
    final int entries;
    private final int row;
    private final int resource;
    private final int resourceLength;

    private FaceFile(byte[] bytes, int id, int entries, int row, int resource, int resourceLength) {
        this.bytes = bytes;
        this.id = id;
        this.entries = entries;
        this.row = row;
        this.resource = resource;
        this.resourceLength = resourceLength;
    }

    static boolean installable(int id) {
        return id >= MIN_ID && id <= MAX_ID;
    }

    static FaceFile parse(byte[] bytes) throws IOException {
        require(bytes.length >= HEADER && bytes.length <= MAX_BYTES);
        ByteBuffer buffer = littleEndian(bytes);
        require(buffer.getInt(0) == 0x7773716c && buffer.getInt(4) == 7);
        int id = buffer.getInt(8);
        int entries = buffer.getInt(16);
        require(id >= 0 && buffer.getInt(12) == bytes.length - HEADER
                && entries > 0 && entries <= (bytes.length - HEADER) / ENTRY);
        int cursor = HEADER + ENTRY * entries;
        require(buffer.getInt(20) == directoryCrc(bytes, cursor));
        int resourceRow = -1;
        for (int row = HEADER; row < HEADER + ENTRY * entries; row += ENTRY) {
            int offset = buffer.getInt(row + 32);
            int length = buffer.getInt(row + 36);
            require(offset == cursor && length >= 0 && length <= bytes.length - cursor);
            require(buffer.getInt(row + 40) == crc(bytes, offset, length));
            if (matches(bytes, row, RESOURCE_NAME)) {
                require(resourceRow < 0 && length >= RESOURCE_HEADER);
                resourceRow = row;
            }
            cursor += length;
        }
        require(resourceRow >= 0 && cursor == bytes.length);
        int resource = buffer.getInt(resourceRow + 32);
        int length = buffer.getInt(resourceRow + 36);
        byte[] letters = Integer.toString(id).getBytes(StandardCharsets.US_ASCII);
        require(buffer.getInt(resource) == 0x6d786677 && matches(bytes, resource + 8, letters));
        int config = buffer.getInt(resource + 40);
        int map = buffer.getInt(resource + 44);
        int images = buffer.getInt(resource + 48);
        require(config >= 0 && map >= 16 && map % 16 == 0 && images >= 0
                && RESOURCE_HEADER + (long) config + map + images == length);
        int imagesStart = RESOURCE_HEADER + config + map;
        boolean fullSizeImage = false;
        for (int offset = RESOURCE_HEADER + config; offset < imagesStart; offset += 16) {
            int entry = resource + offset;
            int start = buffer.getInt(entry);
            int size = buffer.getInt(entry + 4);
            if (buffer.getShort(entry + 8) == 390 && buffer.getShort(entry + 10) == 450
                    && start >= imagesStart && size > 0 && size <= length - start) {
                fullSizeImage = true;
                break;
            }
        }
        if (!fullSizeImage) {
            throw new IOException("El archivo no contiene una imagen de 390 × 450 en el mapa del Redmi.");
        }
        return new FaceFile(bytes, id, entries, resourceRow, resource, length);
    }

    FaceFile withId(int next) throws IOException {
        if (!installable(next)) {
            throw new IOException("El ID debe estar entre 10000 y 11002.");
        }
        if (next == id) return this;
        byte[] updated = bytes.clone();
        int start = resource + 8;
        byte[] encoded = Integer.toString(next).getBytes(StandardCharsets.US_ASCII);
        int oldLength = Integer.toString(id).length();
        int end = start + Math.max(oldLength, encoded.length);
        for (int i = start + oldLength; i <= end; i++) {
            require(updated[i] == 0);
        }
        Arrays.fill(updated, start, end + 1, (byte) 0);
        System.arraycopy(encoded, 0, updated, start, encoded.length);
        ByteBuffer buffer = littleEndian(updated);
        buffer.putInt(8, next);
        buffer.putInt(row + 40, crc(updated, resource, resourceLength));
        buffer.putInt(20, directoryCrc(updated, HEADER + ENTRY * entries));
        return parse(updated);
    }

    private static ByteBuffer littleEndian(byte[] bytes) {
        return ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
    }

    private static boolean matches(byte[] bytes, int offset, byte[] value) {
        for (int index = 0; index < value.length; index++) {
            if (bytes[offset + index] != value[index]) return false;
        }
        return bytes[offset + value.length] == 0;
    }

    private static int directoryCrc(byte[] bytes, int end) {
        CRC32 crc = new CRC32();
        crc.update(bytes, 0, 20);
        crc.update(bytes, HEADER, end - HEADER);
        return (int) crc.getValue();
    }

    private static int crc(byte[] bytes, int offset, int length) {
        CRC32 crc = new CRC32();
        crc.update(bytes, offset, length);
        return (int) crc.getValue();
    }

    private static void require(boolean valid) throws IOException {
        if (!valid) throw new IOException("El .face está dañado o usa una variante de EasyFace incompatible.");
    }
}
