package ro.nibiru.events.rides;

import java.util.Locale;

/** Sample the real closed path at half-block intervals, including distance zero only once. */
public class TrackPoints {
    public static void main(String[] args) {
        var track = new CoasterTrack(26, 11, 2, 3.5, 15, 3, .02, 4);
        int n = (int) Math.ceil(track.length()) * 2;
        for (int i = 0; i < n; ++i) {
            double d = i * track.length() / n;
            var p = track.point(d);
            System.out.printf(Locale.ROOT, "%.9f %.9f %.9f %.9f %.9f %.9f %d%n",
                    d, p.x(), p.y(), p.z(), p.yaw(), p.pitch(), track.onLift(d) ? 1 : 0);
        }
    }
}
