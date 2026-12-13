package ro.nibiru.events.screen;

import java.awt.image.BufferedImage;

/** A player on the LED screens: the face of their skin in big pixels, their name next to it. */
public final class FacePoster {

    private FacePoster() {
    }

    /** @param skin a 64 x 64 (or old 64 x 32) skin, or null: then the name stands alone */
    public static BufferedImage draw(BufferedImage skin, String name, String line, int accent) {
        BufferedImage out = new BufferedImage(288, 160, BufferedImage.TYPE_INT_ARGB);
        Slides.fill(out, Slides.scale(accent, 0.2));
        if (skin != null) {
            Slides.fill(out.getSubimage(8, 4, 108, 108), accent);
            for (int y = 0; y < 104; y++) {
                for (int x = 0; x < 104; x++) {
                    int hat = skin.getRGB(40 + x / 13, 8 + y / 13);
                    out.setRGB(10 + x, 6 + y, 0xFF000000 | ((hat >>> 24) >= 128 ? hat : skin.getRGB(8 + x / 13, 8 + y / 13)));
                }
            }
        }
        int left = skin == null ? 8 : 124;
        word(out.getSubimage(left, 4, 280 - left, 108), line, accent);
        word(out.getSubimage(0, 114, 288, 44), name, 0xFFF5F1EA);
        return out;
    }

    /** In one piece: the font would rather break a name in two than make it smaller. */
    private static void word(BufferedImage box, String text, int argb) {
        PixelFont.drawCentered(box, text, argb, 0, Math.clamp((box.getWidth() - 2) / (PixelFont.width(text) + 2), 1, 5));
    }
}
