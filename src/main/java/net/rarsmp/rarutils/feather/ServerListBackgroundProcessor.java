package net.rarsmp.rarutils.feather;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.awt.image.RescaleOp;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Fits a source image to Feather's 1009x202 server-list banner with tunable zoom and brightness.
 */
public final class ServerListBackgroundProcessor {

    public static final int TARGET_WIDTH = 1009;
    public static final int TARGET_HEIGHT = 202;
    public static final int MAX_BYTES = 512 * 1024;

    private ServerListBackgroundProcessor() {
    }

    public record Options(double scaleMultiplier, double brightness) {
        public Options {
            scaleMultiplier = Math.max(0.75, Math.min(1.5, scaleMultiplier));
            brightness = Math.max(0.5, Math.min(1.0, brightness));
        }

        public static Options defaults() {
            return new Options(1.0, 0.90);
        }
    }

    public static Path process(Path source, Path output, Options options) throws IOException {
        if (!Files.exists(source)) {
            throw new IOException("Source image not found: " + source);
        }
        BufferedImage loaded;
        try (InputStream in = Files.newInputStream(source)) {
            loaded = ImageIO.read(in);
        }
        if (loaded == null) {
            throw new IOException("Unsupported or corrupt image: " + source);
        }

        BufferedImage banner = renderBanner(loaded, options);
        Files.createDirectories(output.getParent());
        writePng(banner, output);
        return output;
    }

    static BufferedImage renderBanner(BufferedImage source, Options options) {
        int workW = TARGET_WIDTH;
        int workH = TARGET_HEIGHT;

        double coverScale = Math.max((double) workW / source.getWidth(), (double) workH / source.getHeight());
        double scale = coverScale * options.scaleMultiplier();
        int scaledW = Math.max(1, (int) Math.round(source.getWidth() * scale));
        int scaledH = Math.max(1, (int) Math.round(source.getHeight() * scale));

        BufferedImage scaled = new BufferedImage(scaledW, scaledH, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = scaled.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        graphics.drawImage(source, 0, 0, scaledW, scaledH, null);
        graphics.dispose();

        int left = Math.max(0, (scaledW - workW) / 2);
        int top = Math.max(0, (scaledH - workH) / 2);
        BufferedImage cropped = scaled.getSubimage(left, top, Math.min(workW, scaledW - left), Math.min(workH, scaledH - top));

        BufferedImage banner = new BufferedImage(TARGET_WIDTH, TARGET_HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D canvas = banner.createGraphics();
        canvas.setColor(java.awt.Color.BLACK);
        canvas.fillRect(0, 0, TARGET_WIDTH, TARGET_HEIGHT);
        canvas.drawImage(cropped, 0, 0, null);
        canvas.dispose();

        if (options.brightness() < 0.999) {
            float b = (float) options.brightness();
            banner = new RescaleOp(new float[]{b, b, b}, new float[]{0, 0, 0}, null).filter(banner, null);
        }
        return banner;
    }

    private static void writePng(BufferedImage image, Path output) throws IOException {
        Path temp = output.resolveSibling(output.getFileName() + ".tmp");
        ImageIO.write(image, "png", temp.toFile());
        if (Files.size(temp) > MAX_BYTES) {
            Files.deleteIfExists(temp);
            throw new IOException("Processed background exceeds 512KB limit");
        }
        Files.move(temp, output, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }
}
