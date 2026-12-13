package ro.nibiru.skate;

import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;

/** Draws every pose without a game: {@code PREVIEW=poses.png ./gradlew test --tests '*PosePreview*'}. */
@EnabledIfEnvironmentVariable(named = "PREVIEW", matches = ".+")
class PosePreview {

    private record Quad(int[] x, int[] y, double depth, Color color) {
    }

    private static final int W = 230, H = 250, SCALE = 88;

    @Test
    void draw() throws Exception {
        record Shot(String name, Consumer<Stance> set) {
        }
        List<Shot> shots = List.of(
                new Shot("ride", s -> { s.crouch = .25; s.arms = .25; }),
                new Shot("push 1", s -> { s.push = .2; s.crouch = .1; s.arms = .2; }),
                new Shot("push 2", s -> { s.push = .55; s.crouch = .1; s.arms = .2; }),
                new Shot("charge", s -> { s.crouch = 1; s.arms = .3; }),
                new Shot("carve left", s -> { s.carve = -1; s.crouch = .35; s.arms = .6; }),
                new Shot("switch", s -> { s.switched = true; s.crouch = .25; s.arms = .25; }),
                new Shot("wall", s -> { s.pitch = 1; s.crouch = .5; s.arms = .4; }),
                new Shot("kickflip", s -> { s.flip = Trick.KICKFLIP; s.flipAt = .35; s.crouch = .55; s.arms = 1; }),
                new Shot("impossible", s -> { s.flip = Trick.IMPOSSIBLE; s.flipAt = .3; s.crouch = .55; s.arms = 1; }),
                new Shot("melon", s -> { s.grab = Trick.MELON; s.crouch = 1; s.arms = 1; }),
                new Shot("indy", s -> { s.grab = Trick.INDY; s.crouch = 1; s.arms = 1; }),
                new Shot("nosegrab", s -> { s.grab = Trick.NOSEGRAB; s.crouch = 1; s.arms = 1; }),
                new Shot("manual", s -> { s.manual = true; s.crouch = .3; s.arms = 1; s.balance = .3; }),
                new Shot("grind", s -> { s.crouch = .5; s.arms = 1; s.balance = -.5; }),
                new Shot("fall 1", s -> { s.fall = .15; s.crouch = .4; }),
                new Shot("fall 2", s -> { s.fall = 1; s.crouch = .4; }));
        BufferedImage out = new BufferedImage(W * 8, H * 4, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setColor(new Color(0x2a1548));
        g.fillRect(0, 0, out.getWidth(), out.getHeight());
        Skin skin = new Skin(Skin.bundled("teen_1"), false, true);
        for (int view = 0; view < 2; view++) {
            for (int i = 0; i < shots.size(); i++) {
                Stance s = new Stance();
                shots.get(i).set().accept(s);
                int cx = i % 8 * W, cy = (i / 8 + view * 2) * H;
                one(g, s, skin, cx + W / 2, cy + H - 40, view == 0 ? 2.4 : .75);
                g.setColor(Color.WHITE);
                g.drawString(shots.get(i).name(), cx + 8, cy + 16);
            }
        }
        ImageIO.write(out, "png", new File(System.getenv("PREVIEW")));
    }

    private static void one(Graphics2D g, Stance s, Skin skin, int ox, int oy, double turn) {
        Pose pose = new Pose();
        pose.set(s);
        List<Quad> quads = new ArrayList<>();
        Quaternionf camera = new Quaternionf().rotateX(.35f).rotateY((float) turn);
        int[][] size = {null, {8, 12, 4}, {8, 8, 8}, {4, 12, 4}, {4, 12, 4}, {4, 6, 4}, {4, 6, 4}, {4, 6, 4}, {4, 6, 4}, null};
        for (int part = 1; part <= 8; part++) {
            int[] d = size[part];
            var colors = skin.colors(part);
            int[] n = {0};
            int p = part;
            Skin.eachSquare(d[0], d[1], d[2], (face, i, j, x, y, z) -> {
                int lx = face == 2 || face == 3 ? 0 : 1, ly = face >= 4 ? 0 : 1, lz = face < 2 ? 0 : 1;
                var c = colors.get(n[0]++);
                quad(quads, pose, p, Pose.PX, camera, ox, oy, new Color(c.asRGB()), x - d[0] / 2f, y - d[1] / 2f, z - d[2] / 2f, lx, ly, lz);
            });
        }
        // deck 6 x 1 x 14, tails and wheels
        for (int x = -3; x < 3; x++) for (int z = -9; z < 9; z++) {
            quad(quads, pose, Pose.BOARD, 1 / 16f, camera, ox, oy, new Color(0x33304a), x, 1 + Math.max(0, Math.abs(z + .5f) - 7) * .4f, z, 1, 0, 1);
            quad(quads, pose, Pose.BOARD, 1 / 16f, camera, ox, oy, new Color(z % 4 == 0 ? 0xf5b014 : 0x8a3ffc), x, Math.max(0, Math.abs(z + .5f) - 7) * .4f, z, 1, 0, 1);
        }
        for (int x : new int[]{-3, 2}) for (int z : new int[]{-6, 4}) for (int k = 0; k < 2; k++) {
            quad(quads, pose, Pose.BOARD, 1 / 16f, camera, ox, oy, Color.WHITE, x, -3, z + k, 1, 2, 0);
            quad(quads, pose, Pose.BOARD, 1 / 16f, camera, ox, oy, Color.LIGHT_GRAY, x + (x > 0 ? 1 : 0), -3, z, 0, 2, 2);
        }
        quads.sort(Comparator.comparingDouble(Quad::depth));
        for (Quad q : quads) {
            g.setColor(q.color);
            g.fillPolygon(q.x, q.y, 4);
        }
    }

    private static void quad(List<Quad> to, Pose pose, int part, float unit, Quaternionf camera, int ox, int oy, Color c, float x, float y, float z,
                             float lx, float ly, float lz) {
        float[][] corners = lx == 0 ? new float[][]{{0, 0, 0}, {0, ly, 0}, {0, ly, lz}, {0, 0, lz}} : ly == 0
                ? new float[][]{{0, 0, 0}, {lx, 0, 0}, {lx, 0, lz}, {0, 0, lz}} : new float[][]{{0, 0, 0}, {lx, 0, 0}, {lx, ly, 0}, {0, ly, 0}};
        int[] px = new int[4], py = new int[4];
        double depth = 0;
        for (int i = 0; i < 4; i++) {
            Vector3f v = new Vector3f(x + corners[i][0], y + corners[i][1], z + corners[i][2]).mul(unit);
            camera.transform(pose.turn[part].transform(v).add(pose.at[part]));
            px[i] = Math.round(ox + v.x * SCALE);
            py[i] = Math.round(oy - v.y * SCALE);
            depth += v.z;
        }
        float shade = ly == 0 ? 1 : lx == 0 ? .75f : .88f;
        to.add(new Quad(px, py, depth, new Color((int) (c.getRed() * shade), (int) (c.getGreen() * shade), (int) (c.getBlue() * shade))));
    }
}
