package ro.nibiru.events.hypeplay;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.List;
import javax.imageio.ImageIO;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.MapMeta;
import org.bukkit.map.MapCanvas;
import org.bukkit.map.MapRenderer;
import org.bukkit.map.MapView;
import ro.nibiru.events.screen.PixelFont;
import ro.nibiru.events.util.Text;

/** A souvenir pixel portrait. One reusable, locked map per guest. */
final class PhotoBooth {
    private final File folder;

    PhotoBooth(File folder) {
        this.folder = folder;
    }

    private File image(int id) {
        return new File(folder, id + ".png");
    }

    void restore(MapView view) throws IOException {
        File png = image(view.getId());
        if (png.exists()) bind(view, ImageIO.read(png));
    }

    void print(Player player) throws IOException {
        folder.mkdirs();
        var index = new File(folder, player.getUniqueId() + ".txt").toPath();
        MapView map = java.nio.file.Files.exists(index)
                ? Bukkit.getMap(Integer.parseInt(java.nio.file.Files.readString(index))) : null;
        if (map == null) {
            map = Bukkit.createMap(player.getWorld());
            java.nio.file.Files.writeString(index, String.valueOf(map.getId()));
        }
        BufferedImage portrait = draw(player.getName(), player.isSneaking(), player.getInventory().getItemInMainHand().getType() != Material.AIR);
        ImageIO.write(portrait, "png", image(map.getId()));
        bind(map, portrait);
        ItemStack gift = new ItemStack(Material.FILLED_MAP);
        MapMeta meta = (MapMeta) gift.getItemMeta();
        meta.setMapView(map);
        meta.displayName(Text.mm("<gold>NEBUNIRU</gold> | " + player.getName()));
        gift.setItemMeta(meta);
        if (!player.getInventory().containsAtLeast(gift, 1) && !player.getInventory().addItem(gift).isEmpty()) {
            player.sendMessage(Text.prefixed("Fa loc in inventar si incearca din nou."));
        }
        player.sendMap(map);
    }

    private static void bind(MapView view, BufferedImage image) {
        view.setLocked(true);
        view.setTrackingPosition(false);
        List.copyOf(view.getRenderers()).forEach(view::removeRenderer);
        view.addRenderer(new MapRenderer(false) {
            boolean drawn;

            @Override
            public void render(MapView map, MapCanvas canvas, Player player) {
                if (!drawn) {
                    canvas.drawImage(0, 0, image);
                    drawn = true;
                }
            }
        });
    }

    static BufferedImage draw(String name, boolean crouch, boolean wave) {
        BufferedImage image = new BufferedImage(128, 128, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        Color dark = new Color(0x291543), pink = new Color(0xff5fb0), cyan = new Color(0x43e0ff);
        g.setColor(pink);
        g.fillRect(0, 0, 128, 128);
        g.setColor(dark);
        g.fillRect(4, 4, 120, 120);
        g.setColor(new Color(0x7837c8));
        g.fillRect(8, 24, 112, 82);
        g.setColor(new Color(0xffb345));
        g.fillOval(32, 32, 64, 64);
        g.setColor(pink);
        for (int i = 0; i < 6; i++) g.fillRect(8, 60 + i * 7, 112, 2 + i);
        int y = crouch ? 55 : 39;
        int n = Math.floorMod(name.hashCode(), 4);
        Color face = new Color(new int[]{0xad6748, 0xd69565, 0xf6c093, 0x7d4637}[n]);
        g.setColor(face);
        g.fillRect(44, y, 40, 40);
        g.fillRect(33, y + 40, 10, 106 - y - 40);
        g.fillRect(85, wave ? y + 16 : y + 40, 10, 106 - y - (wave ? 16 : 40));
        g.setColor(dark);
        g.fillRect(44, y, 40, 10);
        g.fillRect(44, y + 10, 10 + n * 5, 5);
        g.fillRect(49, y + 20, 10, 5);
        g.fillRect(69, y + 20, 10, 5);
        g.fillRect(59, y + 30, 10, 5);
        g.setColor(cyan);
        g.fillRect(44, y + 40, 40, 106 - y - 40);
        g.fillRect(39, y + 15, 5, 15);
        g.fillRect(84, y + 15, 5, 15);
        g.dispose();
        PixelFont.draw(image, "NEBUNIRU", 29, 7, 2, 0xffffe66a);
        PixelFont.draw(image, PixelFont.normalize(name), 64 - PixelFont.width(name) / 2, 111, 1, 0xffffffff);
        return image;
    }
}
