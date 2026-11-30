package cl.niar.esferasredmi;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

final class LinkKeyImport {
    private static final int MAX_TOTAL = 96 * 1024 * 1024;
    private static final int MAX_LINE = 256 * 1024;
    private static final Pattern LOG = Pattern.compile("xiaomifit\\.(?:main|device)\\.log(?:\\.bak(?:\\.\\d+)?)?");
    private static final Pattern MAC = field("mac(?:Address)?", "(?:[0-9a-f]{2}:){1,5}[0-9a-f]{2}");
    private static final Pattern REDMI_MODEL = field("model", "miwear\\.watch\\.q65agl");
    private static final Pattern KEY = field("(?:encryptKey|authKey|huamiAuthKey)", "(?:0x)?[0-9a-f]{32}");

    private LinkKeyImport() {}

    private static Pattern field(String name, String value) {
        return Pattern.compile("(?i)(?<![a-z0-9_])" + name + "[\"']?\\s*[:=]\\s*[\"']?(" + value + ")(?![:a-z0-9_])");
    }

    static byte[] parse(CharSequence input) {
        int start = 0;
        int end = input.length();
        while (start < end && Character.isWhitespace(input.charAt(start))) start++;
        while (end > start && Character.isWhitespace(input.charAt(end - 1))) end--;
        if (end - start == 34 && input.charAt(start) == '0'
                && (input.charAt(start + 1) == 'x' || input.charAt(start + 1) == 'X')) start += 2;
        if (end - start != 32) return null;
        byte[] key = new byte[16];
        for (int i = 0; i < key.length; i++) {
            int hi = Character.digit(input.charAt(start + 2 * i), 16);
            int lo = Character.digit(input.charAt(start + 2 * i + 1), 16);
            if (hi < 0 || lo < 0) {
                Arrays.fill(key, (byte) 0);
                return null;
            }
            key[i] = (byte) ((hi << 4) | lo);
        }
        return key;
    }

    static byte[] read(InputStream source, String address) throws IOException {
        try (BufferedInputStream input = new BufferedInputStream(source)) {
            input.mark(4);
            boolean zip = input.read() == 'P' && input.read() == 'K';
            input.reset();
            return zip ? readZip(input, address) : readText(input, address);
        }
    }

    private static byte[] readZip(InputStream source, String address) throws IOException {
        try (ZipInputStream zip = new ZipInputStream(source);
                Matches matches = new Matches(address)) {
            Budget budget = new Budget();
            int count = 0;
            for (ZipEntry entry; (entry = zip.getNextEntry()) != null; ) {
                if (++count > 128) throw new IOException("El ZIP contiene demasiados archivos.");
                String name = entry.getName().toLowerCase(Locale.ROOT);
                name = name.substring(Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\')) + 1);
                InputStream bounded = new BoundedEntry(zip, budget);
                if (LOG.matcher(name).matches()) {
                    scan(bounded, matches, false);
                } else {
                    byte[] skip = new byte[8192];
                    while (bounded.read(skip) != -1) {
                        // Count every expanded entry without opening any file on disk.
                    }
                }
                zip.closeEntry();
            }
            return matches.result();
        }
    }

    private static byte[] readText(InputStream input, String address) throws IOException {
        try (Matches matches = new Matches(address)) {
            scan(new BoundedEntry(input, new Budget()), matches, true);
            return matches.result();
        }
    }

    private static void scan(InputStream source, Matches matches, boolean allowBareKey) throws IOException {
        InputStreamReader input = new InputStreamReader(source, StandardCharsets.UTF_8);
        StringBuilder line = new StringBuilder();
        char[] buffer = new char[8192];
        boolean first = true;
        boolean overflow = false;
        String blockMac = null;
        int blockLines = 0;
        byte[] bare = null;
        try {
            for (int count; (count = input.read(buffer)) != -1; ) {
                for (int i = 0; i < count; i++) {
                    char c = buffer[i];
                    if (c != '\n') {
                        if (line.length() < MAX_LINE) line.append(c);
                        else overflow = true;
                        continue;
                    }
                    if (!overflow && first && allowBareKey) bare = parse(line);
                    if (!overflow) {
                        if (line.indexOf("\"deviceInfo\"") >= 0 || line.indexOf("\\\"deviceInfo\\\"") >= 0) {
                            blockLines = 40;
                            blockMac = null;
                        }
                        blockMac = scanLine(line, matches, blockLines > 0, blockMac);
                    }
                    if (blockLines > 0) blockLines--;
                    if (!first && !line.toString().isBlank() && bare != null) {
                        Arrays.fill(bare, (byte) 0);
                        bare = null;
                    }
                    line.setLength(0);
                    overflow = false;
                    first = false;
                }
            }
            if (!overflow && line.length() > 0) {
                if (first && allowBareKey) bare = parse(line);
                else if (!line.toString().isBlank() && bare != null) {
                    Arrays.fill(bare, (byte) 0);
                    bare = null;
                }
                scanLine(line, matches, blockLines > 0, blockMac);
            }
            if (bare != null && !overflow) matches.add(bare);
            else if (bare != null) Arrays.fill(bare, (byte) 0);
            bare = null;
        } finally {
            if (bare != null) Arrays.fill(bare, (byte) 0);
            Arrays.fill(buffer, '\0');
            for (int i = 0; i < line.length(); i++) line.setCharAt(i, '\0');
        }
    }

    private static String scanLine(StringBuilder raw, Matches matches, boolean inBlock, String blockMac) {
        if (raw.indexOf("mac") < 0 && raw.indexOf("Mac") < 0 && raw.indexOf("Key") < 0) return blockMac;
        CharSequence line = raw.indexOf("\\\"") < 0 ? raw : raw.toString().replace("\\\"", "\"");
        Matcher mac = MAC.matcher(line);
        String address = mac.find() ? mac.group(1) : null;
        while (mac.find()) {
            if (!mac.group(1).equalsIgnoreCase(address)) return null;
        }
        if (inBlock && address != null) blockMac = address;
        boolean identified = matches.address.equalsIgnoreCase(address == null && inBlock ? blockMac : address);
        // Mi Fitness Global exports only the final two octets in its deviceInfo JSON.
        if (!identified && address != null && address.length() == 5 && raw.indexOf("deviceInfo") >= 0) {
            identified = matches.address.regionMatches(true, matches.address.length() - 5, address, 0, 5)
                    && REDMI_MODEL.matcher(line).find();
        }
        if (!identified) return blockMac;
        Matcher keys = KEY.matcher(line);
        while (keys.find()) {
            matches.add(parse(keys.group(1)));
        }
        return blockMac;
    }

    private static final class Matches implements AutoCloseable {
        final String address;
        byte[] key;
        boolean ambiguous;

        Matches(String address) {
            this.address = address;
        }

        void add(byte[] candidate) {
            if (candidate == null) return;
            if (key == null) {
                key = candidate;
            } else {
                ambiguous |= !Arrays.equals(key, candidate);
                Arrays.fill(candidate, (byte) 0);
            }
        }

        byte[] result() throws IOException {
            if (ambiguous) throw new IOException("El archivo contiene varias claves para este Redmi. Exporta un registro reciente o ingresa la clave actual.");
            if (key == null) throw new IOException("El archivo no contiene una clave identificable para el Redmi vinculado.");
            byte[] result = key;
            key = null;
            return result;
        }

        @Override
        public void close() {
            if (key != null) Arrays.fill(key, (byte) 0);
        }
    }

    private static final class Budget {
        long read;

        void count(int count) throws IOException {
            if (count > 0 && (read += count) > MAX_TOTAL) {
                throw new IOException("El archivo de registros supera el límite de lectura de 96 MiB.");
            }
        }
    }

    private static final class BoundedEntry extends InputStream {
        private final InputStream input;
        private final Budget budget;

        BoundedEntry(InputStream input, Budget budget) {
            this.input = input;
            this.budget = budget;
        }

        @Override
        public int read() throws IOException {
            int value = input.read();
            if (value != -1) budget.count(1);
            return value;
        }

        @Override
        public int read(byte[] bytes, int offset, int length) throws IOException {
            int count = input.read(bytes, offset, length);
            budget.count(count);
            return count;
        }
    }
}
