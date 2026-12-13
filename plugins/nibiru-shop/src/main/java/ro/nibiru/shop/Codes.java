package ro.nibiru.shop;

import java.util.Locale;
import java.util.function.Predicate;
import java.util.random.RandomGenerator;

/** Voucher codes: NBN-XXXX-XXXX, 31^8 possibilities, without the letters people mix up (0/O, 1/I/L). */
final class Codes {

    static final String LETTERS = "23456789ABCDEFGHJKMNPQRSTUVWXYZ";

    private Codes() {
    }

    static String fresh(RandomGenerator random, Predicate<String> taken) {
        while (true) {
            StringBuilder code = new StringBuilder("NBN-");
            for (int i = 0; i < 8; i++) {
                if (i == 4) code.append('-');
                code.append(LETTERS.charAt(random.nextInt(LETTERS.length())));
            }
            if (!taken.test(code.toString())) return code.toString();
        }
    }

    /** What somebody typed at the desk, as it is stored. */
    static String clean(String typed) {
        return typed.strip().toUpperCase(Locale.ROOT);
    }
}
