package ro.nibiru.events.api.brand;

import java.util.Optional;

/**
 * Un brand partener.
 *
 * @param id        identificator, ex. {@code demo-energy}
 * @param name      nume afisat
 * @param color     culoarea principala, hex (ex. {@code #ff4fd8}) - folosita in mesaje, bossbar-uri
 * @param logoGlyph caracterul din fontul resource pack-ului care deseneaza logo-ul, daca exista
 */
public record Brand(String id, String name, String color, Optional<String> logoGlyph) {
}
