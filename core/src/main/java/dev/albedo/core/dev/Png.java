package dev.albedo.core.dev;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.zip.CRC32;
import java.util.zip.DeflaterOutputStream;

/** Writes ARGB pixels as an RGBA PNG with no desktop classes, which core must not use. */
public final class Png {
    private static final byte[] SIGNATURE = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1a, '\n'};
    private static final int BIT_DEPTH = 8, COLOR_RGBA = 6;

    private Png() {}

    /**
     * Writes the file, or logs a harness failure and returns false. The file appears whole or not at all, because the game can
     * quit while a screenshot thread still writes.
     */
    public static boolean save(int[] argb, int width, int height, File png) {
        File part = new File(png.getPath() + ".part");
        try {
            byte[] bytes = encode(argb, width, height);
            try (OutputStream out = new FileOutputStream(part)) {
                out.write(bytes);
            }
            Files.move(part.toPath(), png.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            return true;
        } catch (IOException e) {
            HarnessLog.fail("cannot save " + png + ": " + e);
            return false;
        }
    }

    static byte[] encode(int[] argb, int width, int height) throws IOException {
        ByteArrayOutputStream raw = new ByteArrayOutputStream();
        try (DeflaterOutputStream rows = new DeflaterOutputStream(raw)) {
            for (int y = 0; y < height; y++) {
                rows.write(0);
                for (int x = 0; x < width; x++) {
                    int p = argb[y * width + x];
                    rows.write(p >> 16);
                    rows.write(p >> 8);
                    rows.write(p);
                    rows.write(p >>> 24);
                }
            }
        }
        ByteArrayOutputStream file = new ByteArrayOutputStream();
        file.write(SIGNATURE);
        ByteArrayOutputStream header = new ByteArrayOutputStream();
        DataOutputStream h = new DataOutputStream(header);
        h.writeInt(width);
        h.writeInt(height);
        h.write(new byte[]{BIT_DEPTH, COLOR_RGBA, 0, 0, 0});
        chunk(file, "IHDR", header.toByteArray());
        chunk(file, "IDAT", raw.toByteArray());
        chunk(file, "IEND", new byte[0]);
        return file.toByteArray();
    }

    private static void chunk(ByteArrayOutputStream file, String type, byte[] data) throws IOException {
        byte[] name = type.getBytes(StandardCharsets.US_ASCII);
        CRC32 crc = new CRC32();
        crc.update(name);
        crc.update(data);
        DataOutputStream out = new DataOutputStream(file);
        out.writeInt(data.length);
        out.write(name);
        out.write(data);
        out.writeInt((int) crc.getValue());
    }
}
