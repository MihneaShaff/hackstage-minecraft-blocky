package ro.nibiru.events.fx;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ShaderMarkerTest {

    @Test
    void markedColoursAreRecognisedAndBarelyChange() {
        for (int rgb : new int[]{0x000000, 0xFFFFFF, 0xFF7629, 0x3C8CFF, 0xAA46FF, 0x123456}) {
            int marked = ShaderMarker.mark(rgb);
            assertTrue(ShaderMarker.isMarked(marked));
            for (int shift = 0; shift <= 16; shift += 8) {
                int a = (rgb >> shift) & 0xFF;
                int b = (marked >> shift) & 0xFF;
                assertTrue(Math.abs(a - b) <= 7, "channel moved too far");
            }
        }
    }

    @Test
    void plainWhiteAndCommonColoursAreNotMarked() {
        assertFalse(ShaderMarker.isMarked(0xFFFFFF));
        assertFalse(ShaderMarker.isMarked(0xFF7629));
        assertFalse(ShaderMarker.isMarked(0x000000));
    }
}
