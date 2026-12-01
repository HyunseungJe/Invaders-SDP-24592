package engine;

import java.awt.Font;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPairGenerator;

import javax.imageio.ImageIO;
import javax.net.ssl.SSLContext;
import javax.sound.sampled.AudioFileFormat;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;

/** Exercises the runtime services used by the game without requiring a display or sound device. */
public final class Core {
    public static void main(String[] args) throws Exception {
        Path saves = Path.of(System.getProperty("invaders.storageDir"));
        try (var input = Core.class.getResourceAsStream("/font.ttf")) {
            Font.createFont(Font.TRUETYPE_FONT, input);
        }
        ImageIO.write(new BufferedImage(2, 2, BufferedImage.TYPE_INT_ARGB), "png", new ByteArrayOutputStream());
        AudioFormat format = new AudioFormat(44100, 16, 1, true, false);
        try (var audio = new AudioInputStream(new ByteArrayInputStream(new byte[16]), format, 8)) {
            AudioSystem.write(audio, AudioFileFormat.Type.WAVE, new ByteArrayOutputStream());
        }
        KeyPairGenerator.getInstance("EC").generateKeyPair();
        SSLContext.getDefault();
        Files.writeString(saves.resolve("child-java-home.txt"), System.getProperty("java.home"));
        Files.writeString(saves.resolve("child-process.txt"), Path.of("").toAbsolutePath().toString());
        System.out.println("Bundled game JVM, fonts, images, audio and TLS providers passed.");
    }
}
