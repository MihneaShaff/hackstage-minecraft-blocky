package ro.nibiru.events.texts;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The words of the resort (docs/TEXTS.md): plain letters only, NEBUNIRU instead of the old names, a resort instead of a
 * festival. The same rules as {@code tools/check_texts.py}; here they also know the replacement. Pure Java.
 */
public final class TextRules {

    /** Replace {@code [start, end)} of a text with {@code with}. */
    record Edit(int start, int end, String with) {
    }

    private record Rule(String find, String with) {
    }

    /** Names only code reads, tried first and left alone: packages, links, keys, plugin, file and permission names. */
    private static final String NAMES = "https?://\\S+|\\bro[./]nibiru[\\w./-]*|\\bnibiru:[\\w./-]+"
            + "|\\bNibiru(?:Core|Events|UI|Ui|Props|Whack|Shop|Food|Skate|Courier|Circus)\\w*"
            + "|\\bnibiru(?:[._][\\w*.<>-]+|-[a-z][\\w.-]*)";

    /** The replacement table. The first rule that matches at a position wins, so whole phrases come before words. */
    private static final List<Rule> WORDS = List.of(
            new Rule("ORASUL FESTIVAL", "STATIUNE DE LUX"),
            new Rule("(?i:beach,?\\s*please!?\\s*main stage)", "Plaja, te rog! Scena mare"),
            new Rule("(?i:beach,?\\s*please)", "Plaja, te rog"),
            new Rule("\\bFestivalul (?i:nibiru)", "Statiunea NEBUNIRU"),
            new Rule("(?i:\\bfestivalul nibiru)", "statiunea NEBUNIRU"),
            new Rule("(?i:festivaluri)", "statiuni"),
            new Rule("(?i:\\bprietenii de festival)\\b", "prietenii de vacanta"),
            new Rule("(?i:\\bpe nibiru)\\b", "la NEBUNIRU"),
            new Rule("(?i:\\bla festival)\\b", "la NEBUNIRU"),
            new Rule("\\bUn festival intreg\\b", "O statiune intreaga"),
            new Rule("\\bun festival\\b", "o statiune"),
            new Rule("\\bUn festival\\b", "O statiune"),
            new Rule("(?<=\\b(?:[Tt]he|[Aa]|[Oo]ur|[Yy]our|[Tt]his) )festival\\b", "resort"),
            new Rule("festivalului", "statiunii"),
            new Rule("Festivalului", "Statiunii"),
            new Rule("FESTIVALUL", "STATIUNEA"),
            new Rule("Festivalul", "Statiunea"),
            new Rule("festivalul", "statiunea"),
            new Rule("FESTIVAL", "STATIUNE"),
            new Rule("Festival", "Statiune"),
            new Rule("(?i:festival)", "statiune"),
            new Rule("(?<=/)nibiru\\b", "nebuniru"),
            new Rule("(?i:(?<!nebu)nibiru)", "NEBUNIRU"));

    private static final Pattern FIND = Pattern.compile("(" + NAMES + ")|"
            + String.join("|", WORDS.stream().map(r -> "(" + r.find() + ")").toList()));

    /** Text that is a name as a whole: an id, a key, a colour, a file. YAML values like these are never changed. */
    private static final Pattern ID = Pattern.compile("[a-z0-9_.:/#-]+");

    private TextRules() {
    }

    /** Letters with a mark and typographic signs, written plainly. Symbols the fonts draw (star, coin, arrow) stay. */
    static List<Edit> letters(String s) {
        List<Edit> out = new ArrayList<>();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c < 128) continue;
            String plain = switch (c) {
                case '\u2018', '\u2019', '\u201a' -> "'";
                case '\u201c', '\u201d', '\u201e' -> "\"";
                case '\u2013', '\u2014', '\u2212' -> "-";
                case '\u2026' -> "...";
                case '\u00a0' -> " ";
                default -> null;
            };
            if (plain == null && Character.getType(c) == Character.NON_SPACING_MARK) plain = "";
            if (plain == null && Character.isLetter(c)) {
                char base = Normalizer.normalize(String.valueOf(c), Normalizer.Form.NFD).charAt(0);
                if (base < 128) plain = String.valueOf(base);
            }
            if (plain != null) out.add(new Edit(i, i + 1, plain));
        }
        return out;
    }

    static List<Edit> words(String s) {
        List<Edit> out = new ArrayList<>();
        for (Matcher m = FIND.matcher(s); m.find(); ) {
            for (int g = 0; g < WORDS.size(); g++) {
                if (m.group(g + 2) != null) out.add(new Edit(m.start(), m.end(), WORDS.get(g).with()));
            }
        }
        return out;
    }

    private static String apply(String s, List<Edit> edits) {
        if (edits.isEmpty()) return s;
        StringBuilder sb = new StringBuilder();
        int at = 0;
        for (Edit e : edits) {
            sb.append(s, at, e.start()).append(e.with());
            at = e.end();
        }
        return sb.append(s.substring(at)).toString();
    }

    /** Only the letters: the safety net for every text on its way to a player. */
    public static String plain(String s) {
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) >= 128) return apply(s, letters(s));
        }
        return s;
    }

    public static String fix(String s) {
        String plain = plain(s);
        return apply(plain, words(plain));
    }

    static boolean isId(String s) {
        return ID.matcher(s).matches();
    }
}
