package ro.nibiru.ui;

import org.bukkit.configuration.ConfigurationSection;

/** A text in both languages. Content files write it as {@code {ro: ..., en: ...}} or as one plain string. */
public record Words(String ro, String en) {

    public String in(boolean romanian) {
        return romanian ? ro : en;
    }

    /** Null when the key is missing. */
    static Words read(ConfigurationSection parent, String key) {
        ConfigurationSection both = parent.getConfigurationSection(key);
        if (both == null) {
            String one = parent.getString(key);
            return one == null ? null : new Words(one, one);
        }
        String ro = both.getString("ro"), en = both.getString("en");
        if (ro == null && en == null) return null;
        return new Words(ro == null ? en : ro, en == null ? ro : en);
    }
}
