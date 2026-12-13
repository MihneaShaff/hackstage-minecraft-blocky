package ro.nibiru.events.api.screen;

import java.awt.image.BufferedImage;
import java.time.Duration;

/**
 * The LED screens, for plugins that draw their own picture (a live score, for example). The playlist of the screen
 * waits meanwhile. Main thread only. See docs/SCREENS.md, "Your own picture".
 */
public interface ScreenBoard {

    /**
     * Shows a picture in place of the playlist. Call it again for the next picture: only the pixels that changed go to
     * the players. Draw at the screen's size (128 pixels per block) and hand over a new image each time.
     *
     * @param screen id from screens.yml, or {@code plaza-<brand>}
     * @param time   the playlist comes back after this, also when the caller never releases the screen
     * @return false when there is no such screen
     */
    boolean show(String screen, BufferedImage picture, Duration time);

    /** Gives the screen back to its playlist now. Does nothing when it shows no picture of {@link #show}. */
    void release(String screen);

    /** Writes centred text in the pixel font of the screens, as large as fits up to {@code maxScale}. */
    void write(BufferedImage area, String text, int argb, int maxScale);

    /** For a server that has no screens. */
    ScreenBoard NONE = new ScreenBoard() {
        @Override
        public boolean show(String screen, BufferedImage picture, Duration time) {
            return false;
        }

        @Override
        public void release(String screen) {
        }

        @Override
        public void write(BufferedImage area, String text, int argb, int maxScale) {
        }
    };
}
