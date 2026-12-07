package org.pindb.service;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.*;

class ApplicationIconRegressionTest {
    @Test
    void sharedIconIsSquareAndMatchesThePackagedResource() throws Exception {
        Path source = Path.of("src/main/resources/org/pindb/app/icon.png");
        var image = ImageIO.read(source.toFile());
        assertNotNull(image);
        assertEquals(512, image.getWidth());
        assertEquals(image.getWidth(), image.getHeight());
        try (var resource = getClass().getResourceAsStream("/org/pindb/app/icon.png")) {
            assertNotNull(resource);
            assertArrayEquals(Files.readAllBytes(source), resource.readAllBytes());
        }
    }

    @Test
    void windowsIconContainsValidNativeFramesAndAssociation() throws Exception {
        Path path = Path.of("build/jpackage/windows/PinDB.ico");
        byte[] bytes = Files.readAllBytes(path);
        ByteBuffer ico = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
        assertEquals(0, Short.toUnsignedInt(ico.getShort()));
        assertEquals(1, Short.toUnsignedInt(ico.getShort()));
        int[] sizes = {16, 24, 32, 48, 64, 128, 256};
        assertEquals(sizes.length, Short.toUnsignedInt(ico.getShort()));
        int offset = 6 + sizes.length * 16;
        for (int size : sizes) {
            int dimension = size == 256 ? 0 : size;
            assertEquals(dimension, Byte.toUnsignedInt(ico.get()));
            assertEquals(dimension, Byte.toUnsignedInt(ico.get()));
            assertEquals(0, Byte.toUnsignedInt(ico.get()));
            assertEquals(0, Byte.toUnsignedInt(ico.get()));
            assertEquals(1, Short.toUnsignedInt(ico.getShort()));
            assertEquals(32, Short.toUnsignedInt(ico.getShort()));
            int stride = ((size + 31) / 32) * 4;
            int length = 40 + size * size * 4 + stride * size;
            assertEquals(length, ico.getInt());
            assertEquals(offset, ico.getInt());
            assertTrue(offset + length <= bytes.length);
            assertEquals(40, ico.getInt(offset));
            assertEquals(size, ico.getInt(offset + 4));
            assertEquals(size * 2, ico.getInt(offset + 8));
            assertEquals(32, Short.toUnsignedInt(ico.getShort(offset + 14)));
            // Each frame must contain visible, non-uniform artwork.
            int first = ico.getInt(offset + 40);
            boolean varied = false;
            boolean visible = false;
            for (int i = 0; i < size * size; i++) {
                int pixel = ico.getInt(offset + 40 + i * 4);
                varied |= pixel != first;
                visible |= (pixel >>> 24) != 0;
            }
            assertTrue(varied && visible, "Invalid artwork at size " + size);
            offset += length;
        }
        assertEquals(bytes.length, offset);
        Properties associations = new Properties();
        try (var stream = Files.newInputStream(Path.of("build/jpackage/windows/pindb-file-associations.properties"))) {
            associations.load(stream);
        }
        assertEquals("pindb", associations.getProperty("extension"));
        assertEquals(path.toAbsolutePath().normalize(), Path.of(associations.getProperty("icon")).toAbsolutePath().normalize());
    }
}
