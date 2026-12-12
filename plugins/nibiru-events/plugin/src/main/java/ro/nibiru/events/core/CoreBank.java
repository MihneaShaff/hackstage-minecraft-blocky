package ro.nibiru.events.core;

import java.util.UUID;
import org.bukkit.entity.Player;
import ro.nibiru.core.api.points.PointsBank;
import ro.nibiru.events.points.PointsService;

/** Our points as the core's {@link PointsBank}, so every module earns and spends the same currency. */
record CoreBank(PointsService points) implements PointsBank {

    @Override
    public int balance(UUID player) {
        return points.balance(player);
    }

    @Override
    public int award(Player player, int amount, String source, String reason) {
        return points.award(player, amount, source, reason);
    }

    @Override
    public boolean spend(Player player, int amount, String order, String reason) {
        return switch (points.spend(player.getUniqueId(), amount, order, reason).status()) {
            case OK, ALREADY_DONE -> true;
            case NOT_ENOUGH, UNKNOWN_PLAYER, BAD_REQUEST -> false;
        };
    }

    @Override
    public void refund(Player player, int amount, String reason) {
        if (amount > 0) {
            points.adjust(player.getUniqueId(), player.getName(), amount, "refund:" + reason);
        }
    }

    @Override
    public String unit() {
        return points.unit();
    }
}
