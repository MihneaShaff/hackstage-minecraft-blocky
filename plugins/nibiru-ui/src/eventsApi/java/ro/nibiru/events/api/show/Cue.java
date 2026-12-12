package ro.nibiru.events.api.show;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public record Cue(int atTick, String type, Map<String, Object> params) {
    public Optional<String> string(String key) {
        throw new UnsupportedOperationException();
    }

    public String requireString(String key) {
        throw new UnsupportedOperationException();
    }

    public double number(String key, double fallback) {
        throw new UnsupportedOperationException();
    }

    public List<String> strings(String key) {
        throw new UnsupportedOperationException();
    }
}
