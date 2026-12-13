import ro.nibiru.events.screen.PixelFont;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.List;

/**
 * Renders the LED board of the plaza games offline (docs/PLAZA-GAMES.md), with the real pixel font of the screens:
 * tools/rt sh 'javac -d /tmp/pb -cp ... ; java -cp /tmp/pb:... PlazaBoards out-dir'
 */
public final class PlazaBoards {
    public static void main(String[] args) throws Exception {
        Class<?> board = Class.forName("ro.nibiru.plaza.Board"), view = Class.forName("ro.nibiru.plaza.Board$View"),
                pen = Class.forName("ro.nibiru.plaza.Board$Pen");
        Object write = Proxy.newProxyInstance(pen.getClassLoader(), new Class<?>[]{pen}, (p, m, a) -> {
            PixelFont.drawCentered((BufferedImage) a[0], (String) a[1], (Integer) a[2], 0, (Integer) a[3]);
            return null;
        });
        Constructor<?> make = board.getDeclaredConstructor(String.class, String.class, String.class, BufferedImage.class, pen);
        make.setAccessible(true);
        Constructor<?> v = view.getDeclaredConstructors()[0];
        v.setAccessible(true);
        Method paint = board.getDeclaredMethod("paint", view);
        paint.setAccessible(true);
        String dir = "plugins/nibiru-events/plugin/src/main/resources/screens/plaza/";
        Object[][] cases = {
                {"bulbuc", "#331747", "#f53965", "#41f6cd", "Sari in bula!", "SCOR", "12", "", 0.55, 0.6, List.of(true, true, false, true, true)},
                {"vinacu", "#003f46", "#23ebaa", "#ffba30", "Taxi, taxi!", "ECHIPA", "31", "SERIE X4", 0.8, 0.2, List.of(true, true, true, true)},
                {"opa", "#37175b", "#ff62b3", "#fbea5c", "Nu clipi!", "BRAVO!", "17", "VLAD", 1.0, 0.0, List.of(true, false, true, true, true, true, true)},
                {"transilvampira", "#21154c", "#9980ff", "#ffc845", "Cifrul cu colti", "INCEPE IN", "5", "CALCA PE TEREN", 0.0, 1.0, List.of()},
        };
        new File(args[0]).mkdirs();
        for (Object[] c : cases) {
            BufferedImage logo = ImageIO.read(new File(dir + c[0] + "-32.png"));
            Object b = make.newInstance(c[1], c[2], c[3], logo, write);
            Object view1 = v.newInstance(c[4], c[5], c[6], c[7], c[8], c[9], c[10]);
            ImageIO.write((BufferedImage) paint.invoke(b, view1), "png", new File(args[0], "board-" + c[0] + ".png"));
        }
    }
}
