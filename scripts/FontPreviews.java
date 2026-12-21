import com.veloster.vehicle.BundledFonts;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.font.TextLayout;
import java.awt.image.BufferedImage;
import java.awt.image.IndexColorModel;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;

/**
 * Regenerate the bundled font samples from the repository root with JDK 17.
 * javac -encoding UTF-8 -sourcepath shared/src -d build/font-previews scripts/FontPreviews.java
 * java -Djava.awt.headless=true -cp build/font-previews FontPreviews
 *
 * Keep the four lines and their baselines in sync with SettingsPanel.fonts.
 * Only the sample text is baked. The panel draws its own localized labels.
 */
public final class FontPreviews {
    private static final Path ASSETS = Path.of("apps/dashboard/assets");
    private static final String[] SAMPLE = {
        "가나다라 벨로스터 N", "목적지까지 12.4 km", "서울특별시 강남구 테헤란로 152", "ABCDEFG abcdefg 0123456789"
    };
    private static final int[] SIZE = {26, 21, 16, 16}, BASELINE = {32, 80, 123, 161};

    private static Font face(String file) throws Exception {
        return Font.createFont(Font.TRUETYPE_FONT, ASSETS.resolve(BundledFonts.DIR).resolve(file).toFile());
    }

    private static BufferedImage preview(BundledFonts.Font family) throws Exception {
        Font regular = face(family.regular);
        Font bold = family.bold == null ? regular.deriveFont(Font.BOLD) : face(family.bold);
        BufferedImage mask = new BufferedImage(288, 184, BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D g = mask.createGraphics();
        try {
            g.setColor(Color.WHITE);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
            for (int i = 0; i < SAMPLE.length; i++) {
                Font font = (i == 1 ? bold : regular).deriveFont((float) SIZE[i]);
                if (font.canDisplayUpTo(SAMPLE[i]) != -1)
                    throw new IllegalArgumentException(family.name + " missing glyph in " + SAMPLE[i]);
                TextLayout line = new TextLayout(SAMPLE[i], font, g.getFontRenderContext());
                if (line.getAdvance() > 280) {
                    font = font.deriveFont(SIZE[i] * 280f / line.getAdvance());
                    line = new TextLayout(SAMPLE[i], font, g.getFontRenderContext());
                }
                Rectangle bounds = line.getPixelBounds(g.getFontRenderContext(), 4, BASELINE[i]);
                if (!new Rectangle(1, 1, 286, 182).contains(bounds))
                    throw new IllegalArgumentException(family.name + " clipped line " + i + " " + bounds);
                line.draw(g, 4, BASELINE[i]);
            }
        } finally {
            g.dispose();
        }
        // Store the coverage as alpha using the panel's WHITE color for every palette entry.
        int[] colors = new int[256];
        for (int i = 0; i < colors.length; i++) colors[i] = (i << 24) | 0xe1edf2;
        IndexColorModel palette = new IndexColorModel(8, 256, colors, 0, true, 0, mask.getRaster().getTransferType());
        return new BufferedImage(palette, mask.getRaster(), false, null);
    }

    public static void main(String[] args) throws Exception {
        Path out = Files.createDirectories(ASSETS.resolve("font-previews"));
        for (BundledFonts.Font family : BundledFonts.FONTS)
            ImageIO.write(preview(family), "png", out.resolve(family.regular + ".png").toFile());
    }
}
