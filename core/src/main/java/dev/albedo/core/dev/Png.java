package dev.albedo.core.dev;

import java.io.BufferedOutputStream;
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

/** Writes ARGB pixels as a PNG with no desktop classes, which core must not use. */
public final class Png {
    private static final byte[] SIGNATURE = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1a, '\n'};
    private static final int BIT_DEPTH = 8, COLOR_RGB = 2, COLOR_RGBA = 6;

    private Png() {}

    /**
     * Writes the file, or logs a harness failure and returns false. The file appears whole or not at all, because the game can
     * quit while a screenshot thread still writes. With {@code alpha} false the PNG has no alpha channel, for frames of the game,
     * whose framebuffer alpha means nothing.
     */
    public static boolean save(int[] argb, int width, int height, boolean alpha, File png) {
        File part = new File(png.getPath() + ".part");
        try {
            try (OutputStream out = new BufferedOutputStream(new FileOutputStream(part))) {
                write(argb, width, height, alpha, out);
            }
            Files.move(part.toPath(), png.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            return true;
        } catch (IOException e) {
            part.delete();
            HarnessLog.fail("cannot save " + png + ": " + e);
            return false;
        }
    }

    static byte[] encode(int[] argb, int width, int height, boolean alpha) throws IOException {
        ByteArrayOutputStream file = new ByteArrayOutputStream();
        write(argb, width, height, alpha, file);
        return file.toByteArray();
    }

    private static void write(int[] argb, int width, int height, boolean alpha, OutputStream file) throws IOException {
        ByteArrayOutputStream pixels = new ByteArrayOutputStream();
        try (DeflaterOutputStream rows = new DeflaterOutputStream(pixels)) {
            byte[] row = new byte[1 + (alpha ? 4 : 3) * width];
            for (int y = 0; y < height; y++) {
                for (int x = 0, i = 1; x < width; x++) {
                    int p = argb[y * width + x];
                    row[i++] = (byte) (p >> 16);
                    row[i++] = (byte) (p >> 8);
                    row[i++] = (byte) p;
                    if (alpha) row[i++] = (byte) (p >>> 24);
                }
                rows.write(row);
            }
        }
        ByteArrayOutputStream header = new ByteArrayOutputStream();
        DataOutputStream h = new DataOutputStream(header);
        h.writeInt(width);
        h.writeInt(height);
        h.write(new byte[]{BIT_DEPTH, (byte) (alpha ? COLOR_RGBA : COLOR_RGB), 0, 0, 0});
        file.write(SIGNATURE);
        chunk(file, "IHDR", header.toByteArray());
        chunk(file, "IDAT", pixels.toByteArray());
        chunk(file, "IEND", new byte[0]);
    }

    private static void chunk(OutputStream file, String type, byte[] data) throws IOException {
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
