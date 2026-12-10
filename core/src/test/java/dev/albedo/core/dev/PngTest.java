package dev.albedo.core.dev;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.zip.InflaterInputStream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

class PngTest {
    @Test
    void theImageDataHoldsEachRowAsRgbaAfterAFilterByte() throws IOException {
        byte[] rows = rows(Png.encode(new int[]{0x80112233, 0xff445566}, 2, 1, true), 9);
        assertArrayEquals(new byte[]{0, 0x11, 0x22, 0x33, (byte) 0x80, 0x44, 0x55, 0x66, (byte) 0xff}, rows);
    }

    @Test
    void anOpaqueImageHasNoAlphaChannel() throws IOException {
        byte[] rows = rows(Png.encode(new int[]{0x80112233, 0xff445566}, 2, 1, false), 7);
        assertArrayEquals(new byte[]{0, 0x11, 0x22, 0x33, 0x44, 0x55, 0x66}, rows);
    }

    /** The inflated image data of a 2 x 1 PNG, after checking its size in the header. */
    private static byte[] rows(byte[] png, int length) throws IOException {
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(png));
        in.skipBytes(8);
        assertEquals(13, in.readInt());
        in.skipBytes(4);
        assertEquals(2, in.readInt());
        assertEquals(1, in.readInt());
        in.skipBytes(5 + 4);
        byte[] data = new byte[in.readInt()];
        in.skipBytes(4);
        in.readFully(data);
        byte[] rows = new byte[length];
        new DataInputStream(new InflaterInputStream(new ByteArrayInputStream(data))).readFully(rows);
        return rows;
    }
}
