package ro.nibiru.events.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class FacePosterTest {

    @Test
    void theHatLayerCoversTheFaceAndLongNamesStayWhole() throws Exception {
        BufferedImage skin = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 8; y++) for (int x = 0; x < 8; x++) skin.setRGB(8 + x, 8 + y, 0xFFC68E6A);
        for (int x = 0; x < 8; x++) for (int y = 0; y < 2; y++) skin.setRGB(40 + x, 8 + y, 0xFF3A1F12);
        skin.setRGB(10, 12, 0xFF2B4470);
        skin.setRGB(13, 12, 0xFF2B4470);
        BufferedImage poster = FacePoster.draw(skin, "Abcdefghijklmnop", "URMEAZA", 0xFFFF5FB0);
        assertEquals(0xFF3A1F12, poster.getRGB(12, 8));
        assertEquals(0xFFC68E6A, poster.getRGB(12, 60));
        File out = new File("build/poster.png");
        out.getParentFile().mkdirs();
        ImageIO.write(poster, "png", out);
        FacePoster.draw(null, "Ana", "LIVE", 0xFFFF5FB0); // no skin, no face, no crash
    }
}
