package net.kubecraft.craftengine;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.Random;

/**
 * Generates deterministic 16x16 placeholder textures so an item defined only by an id
 * still gets a distinct look on both Java and Bedrock clients.
 */
public final class TextureGenerator {

    private static final int SIZE = 16;

    private TextureGenerator() {
    }

    public static void writePlaceholder(File target, String id) throws IOException {
        File parent = target.getParentFile();
        if (parent != null && !parent.isDirectory() && !parent.mkdirs()) {
            throw new IOException("cannot create texture directory " + parent);
        }
        Random random = new Random(id.hashCode());
        float hue = random.nextFloat();
        Color base = Color.getHSBColor(hue, 0.55f + random.nextFloat() * 0.25f, 0.80f);
        Color border = base.darker().darker();
        Color accent = base.brighter();

        BufferedImage image = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.setColor(base);
            graphics.fillRect(0, 0, SIZE, SIZE);
            graphics.setColor(border);
            graphics.drawRect(0, 0, SIZE - 1, SIZE - 1);
            graphics.setColor(accent);
            for (int i = 2; i < SIZE - 2; i += 3) {
                graphics.fillRect(i, i, 2, 2);
            }
        } finally {
            graphics.dispose();
        }
        ImageIO.write(image, "png", target);
    }
}