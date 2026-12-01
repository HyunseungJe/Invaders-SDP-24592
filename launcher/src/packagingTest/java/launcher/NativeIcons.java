package launcher;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import javax.imageio.ImageIO;

/** Produces platform icon containers from the same artwork used by the window. */
public final class NativeIcons {
    private NativeIcons() { }

    public static void main(String[] arguments) throws Exception {
        Path directory = Path.of(arguments[0]);
        Files.createDirectories(directory);
        Files.write(directory.resolve("launcher.png"), png(512));
        Files.write(directory.resolve("launcher.ico"), windowsIcon());
        Files.write(directory.resolve("launcher.icns"), macIcon());
    }

    private static byte[] png(int size) throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        if (!ImageIO.write(LauncherIcon.image(size), "png", bytes)) throw new IllegalStateException("PNG writer unavailable");
        return bytes.toByteArray();
    }

    private static byte[] windowsIcon() throws Exception {
        int[] sizes = { 16, 24, 32, 48, 64, 128, 256 };
        List<byte[]> images = new ArrayList<>();
        for (int size : sizes) images.add(png(size));
        int headerSize = 6 + 16 * sizes.length;
        int length = headerSize + images.stream().mapToInt(image -> image.length).sum();
        ByteBuffer icon = ByteBuffer.allocate(length).order(ByteOrder.LITTLE_ENDIAN);
        icon.putShort((short) 0).putShort((short) 1).putShort((short) sizes.length);
        int offset = headerSize;
        for (int i = 0; i < sizes.length; i++) {
            // Zero denotes 256 pixels in the ICO directory.
            icon.put((byte) sizes[i]).put((byte) sizes[i]).put((byte) 0).put((byte) 0);
            icon.putShort((short) 1).putShort((short) 32).putInt(images.get(i).length).putInt(offset);
            offset += images.get(i).length;
        }
        for (byte[] image : images) icon.put(image);
        return icon.array();
    }

    private static byte[] macIcon() throws Exception {
        String[] types = { "ic07", "ic08", "ic09", "ic10" };
        int[] sizes = { 128, 256, 512, 1024 };
        ByteArrayOutputStream entries = new ByteArrayOutputStream();
        try (DataOutputStream output = new DataOutputStream(entries)) {
            for (int i = 0; i < sizes.length; i++) {
                byte[] image = png(sizes[i]);
                output.writeBytes(types[i]);
                output.writeInt(8 + image.length);
                output.write(image);
            }
        }
        ByteArrayOutputStream icon = new ByteArrayOutputStream();
        try (DataOutputStream output = new DataOutputStream(icon)) {
            output.writeBytes("icns");
            output.writeInt(8 + entries.size());
            entries.writeTo(output);
        }
        return icon.toByteArray();
    }
}
