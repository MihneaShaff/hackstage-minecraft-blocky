package ro.nibiru.events.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class FxRuntimeTest {
    @Test void budgetsApplyTogether() {
        assertEquals(150, FxRuntime.available(0, 0));
        assertEquals(1, FxRuntime.available(40, 149));
        assertEquals(2, FxRuntime.available(598, 23));
        assertEquals(0, FxRuntime.available(600, 0));
        assertEquals(0, FxRuntime.available(200, 150));
    }

    @Test void jobsSkipMissedFramesAndCancel() {
        List<Integer> frames = new ArrayList<>();
        var job = new FxRuntime.Job(1000, 12, 2, frames::add);
        for (long millis : new long[]{990, 1000, 1001, 1050, 1300, 1301, 1450}) job.update(millis);
        job.cancel();
        job.update(1600);
        assertEquals(List.of(0, 6, 9), frames);
        var once = new FxRuntime.Job(1900, 1, 1, frames::add);
        once.update(1899);
        once.update(2200);
        once.update(3300);
        assertEquals(List.of(0, 6, 9, 0), frames);
    }
}
