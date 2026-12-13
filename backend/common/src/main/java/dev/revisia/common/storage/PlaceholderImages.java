package dev.revisia.common.storage;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;

/** Images PNG générées (avatars, couvertures) pour les données de test : un fond coloré et un texte centré. */
// [EXPLICATION] Dessine des images PNG simples (fond coloré + texte) pour les données de démonstration :
// avatars des comptes de test et couvertures des cours d'exemple.
public final class PlaceholderImages {

    private static final Color[] PALETTE = {
            new Color(0x3F51B5), new Color(0x009688), new Color(0xE91E63), new Color(0xFF9800),
            new Color(0x673AB7), new Color(0x4CAF50), new Color(0x2196F3), new Color(0x795548),
            new Color(0x607D8B), new Color(0xF44336)
    };

    private PlaceholderImages() {
    }

    public static byte[] png(int width, int height, String text, int seed) {
        BufferedImage img = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            Color base = PALETTE[Math.floorMod(seed, PALETTE.length)];
            g.setPaint(new GradientPaint(0, 0, base, width, height, base.darker()));
            g.fillRect(0, 0, width, height);

            g.setColor(Color.WHITE);
            int size = Math.max(12, Math.min(height / 2, width / Math.max(4, text.length())) );
            Font font = new Font(Font.SANS_SERIF, Font.BOLD, size);
            g.setFont(font);
            FontMetrics fm = g.getFontMetrics();
            while (fm.stringWidth(text) > width * 0.9 && size > 10) {
                g.setFont(font = font.deriveFont((float) --size));
                fm = g.getFontMetrics();
            }
            int x = (width - fm.stringWidth(text)) / 2;
            int y = (height - fm.getHeight()) / 2 + fm.getAscent();
            g.drawString(text, x, y);
        } finally {
            g.dispose();
        }
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            ImageIO.write(img, "png", out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
