package ro.nibiru.whack;

import org.bukkit.entity.Player;

interface Visual {
  void show(Player p);

  void hide(Player p);

  void close();

  default void animate(String action) {}
}
