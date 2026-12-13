package ro.nibiru.events.api.campaign;

/**
 * O recompensa acordata la finalizarea unei campanii.
 *
 * @param type  felul recompensei
 * @param value pentru COMMAND: comanda (cu {@code {player}}); pentru MESSAGE: textul;
 *              pentru COSMETIC: id-ul modelului din resource pack, ex. {@code nibiru:cosmetic/demo_cap}
 */
public record Reward(Type type, String value) {

    public enum Type {
        COMMAND,
        MESSAGE,
        COSMETIC
    }
}
