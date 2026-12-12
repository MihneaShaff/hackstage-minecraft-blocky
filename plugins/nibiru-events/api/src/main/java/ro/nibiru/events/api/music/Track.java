package ro.nibiru.events.api.music;

/**
 * O piesa folosita intr-un show (definita in {@code tracks.yml}).
 *
 * @param id           identificator, ex. {@code demo-128}
 * @param name         nume afisat
 * @param sound        sunetul din resource pack, ex. {@code nibiru:music.demo_128}
 * @param grid         tempo-ul si sectiunile piesei
 * @param lengthMillis durata fisierului audio
 */
public record Track(String id, String name, String sound, BeatGrid grid, long lengthMillis) {
}
