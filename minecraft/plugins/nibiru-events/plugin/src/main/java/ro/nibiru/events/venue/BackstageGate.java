package ro.nibiru.events.venue;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import ro.nibiru.events.life.Walkable;
import ro.nibiru.events.stage.AccessZones;
import ro.nibiru.events.util.Text;

final class BackstageGate {
    private static boolean allowed(Player player) {
        return AccessZones.admitted(player) || player.hasPermission("nibiru.events.artist");
    }

    // Keep the bars closed. Admit only the player who presented their pass.
    static void click(World world, PlayerInteractEvent event) {
        var b=event.getClickedBlock();
        if (event.getHand()!=EquipmentSlot.HAND || event.getAction()!=Action.RIGHT_CLICK_BLOCK ||
                b==null || b.getWorld()!=world || b.getZ()!=176 || b.getX()<46 || b.getX()>48 ||
                b.getY()<80 || b.getY()>82) return;
        event.setCancelled(true);
        var player=event.getPlayer();
        if (player.getLocation().distanceSquared(b.getLocation().add(.5,.5,.5))>36) return;
        if (player.getLocation().getZ()<176.5) cross(player,false);
        else if (allowed(player)) cross(player,true);
        else deny(player);
    }

    static void check(World world) {
        for (Player player : world.getPlayers()) {
            Location at=player.getLocation();
            if (at.getY()<79 || at.getY()>=90 || !BackstagePlan.inside(at.getBlockX(),at.getBlockZ())
                    || allowed(player)) continue;
            deny(player);
            cross(player,false);
        }
    }

    private static void deny(Player player) {
        player.sendActionBar(Text.mm("<gold>Acces doar cu permis de artist sau de echipa.</gold>"));
    }

    private static void cross(Player player,boolean enter) {
        Location target=new Location(player.getWorld(),47.5,80,enter?173.5:178.5,enter?180:0,0);
        Walkable.near(target,l -> enter ? l.getZ()<176 : l.getZ()>=177).ifPresent(l -> {
            player.leaveVehicle();
            if (player.teleport(l)) player.setFallDistance(0);
        });
    }
}
