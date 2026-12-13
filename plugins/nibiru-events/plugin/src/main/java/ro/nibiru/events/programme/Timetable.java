package ro.nibiru.events.programme;

import java.time.Instant;
import java.util.List;

/**
 * The daily timetable as this plugin reads it. NibiruUI owns it (festival.yml and the organisers' live changes), so there
 * is nothing here that writes times. {@link UiTimetable} is the one that runs; tests use a list.
 */
public interface Timetable {

    /** One run of an act. {@code place} is an id from festival.yml, also the id of the stage in programme.yml. */
    record Slot(String act, String title, String place, Instant start, Instant end) {

        boolean live(Instant now) {
            return !now.isBefore(start) && now.isBefore(end);
        }

        /** Stays the same while organisers move the end of a live act. */
        String key() {
            return act + "@" + start.getEpochSecond();
        }
    }

    /** Slots that overlap {@code [from, to)}, by start time. Empty when there is no timetable. */
    List<Slot> between(Instant from, Instant to);

    /** Where it comes from, for {@code /ne program status}. */
    String source();
}
