package ro.nibiru.events.cinematic;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class TimelineTest {

    @Test
    void handsOutEachItemOnceInTimeOrder() {
        var timeline = new Timeline<>(List.of(
                new Timeline.Entry<>(2.0, 0, "b"),
                new Timeline.Entry<>(0.0, 0, "a"),
                new Timeline.Entry<>(2.0, 0, "c"),
                new Timeline.Entry<>(5.5, 1, "d")));
        assertEquals(List.of("a"), items(timeline.due(0)));
        assertTrue(timeline.due(1.99).isEmpty());
        assertEquals(List.of("b", "c"), items(timeline.due(2.0)), "same time keeps file order");
        assertTrue(timeline.due(2.0).isEmpty(), "never twice");
        assertEquals(1, timeline.remaining());
        assertEquals(List.of("d"), items(timeline.due(60)));
        assertEquals(0, timeline.remaining());
    }

    @Test
    void aLateTickFiresEverythingItMissed() {
        var timeline = new Timeline<>(List.of(new Timeline.Entry<>(1.0, 0, 1), new Timeline.Entry<>(1.5, 0, 2),
                new Timeline.Entry<>(1.7, 0, 3)));
        assertEquals(List.of(1, 2, 3), items(timeline.due(2.3)));
    }

    @Test
    void shotsFollowEachOther() {
        double[] starts = Timeline.starts(new double[]{12, 14, 20});
        assertArrayEquals(new double[]{0, 12, 26, 46}, starts, 1e-9);
        assertEquals(0, Timeline.shotAt(starts, 0));
        assertEquals(0, Timeline.shotAt(starts, 11.99));
        assertEquals(1, Timeline.shotAt(starts, 12));
        assertEquals(2, Timeline.shotAt(starts, 45.9));
        assertEquals(-1, Timeline.shotAt(starts, 46));
        assertEquals(0, Timeline.shotAt(starts, -1), "before the start: the first shot");
    }

    private static <T> List<T> items(List<Timeline.Entry<T>> entries) {
        return entries.stream().map(Timeline.Entry::item).toList();
    }
}
