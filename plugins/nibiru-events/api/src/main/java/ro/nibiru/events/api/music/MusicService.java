package ro.nibiru.events.api.music;

import java.util.Collection;
import java.util.Optional;

/** Piesele cunoscute de platforma (din {@code tracks.yml}), cu tempo si sectiuni. */
public interface MusicService {

    Collection<Track> tracks();

    Optional<Track> track(String id);
}
