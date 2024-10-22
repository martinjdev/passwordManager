package passwordmanager.generator;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;

/** Generates random passwords with {@link SecureRandom}. */
public final class PasswordGenerator {

    public static final String UPPERCASE = "ABCDEFGHIJKLMNOPQRSTUVWXYZ";
    public static final String LOWERCASE = "abcdefghijklmnopqrstuvwxyz";
    public static final String DIGITS = "0123456789";
    // Excludes quotes, backtick and backslash
    public static final String SYMBOLS = "!#$%&()*+,-./:;<=>?@[]^_{|}~";

    public static final int MIN_LENGTH = 8;
    public static final int MAX_LENGTH = 64;

    public record Options(int length, boolean uppercase, boolean lowercase, boolean digits, boolean symbols) {

        public static final Options DEFAULT = new Options(20, true, true, true, true);

        public Options {
            if (length < MIN_LENGTH || length > MAX_LENGTH) {
                throw new IllegalArgumentException("Length must be " + MIN_LENGTH + " to " + MAX_LENGTH);
            }
            if (!(uppercase || lowercase || digits || symbols)) {
                throw new IllegalArgumentException("Pick at least one kind of character");
            }
        }

        List<String> characterSets() {
            List<String> sets = new ArrayList<>();
            if (uppercase) {
                sets.add(UPPERCASE);
            }
            if (lowercase) {
                sets.add(LOWERCASE);
            }
            if (digits) {
                sets.add(DIGITS);
            }
            if (symbols) {
                sets.add(SYMBOLS);
            }
            return sets;
        }

        // length * log2(pool size)
        public double entropyBits() {
            int pool = characterSets().stream().mapToInt(String::length).sum();
            return length * Math.log(pool) / Math.log(2);
        }
    }

    private final SecureRandom random = new SecureRandom();

    public String generate(Options options) {
        List<String> sets = options.characterSets();
        String all = String.join("", sets);
        char[] password = new char[options.length()];
        int i = 0;
        for (String set : sets) {
            password[i++] = pick(set); // at least one from each selected set
        }
        while (i < password.length) {
            password[i++] = pick(all);
        }
        // Fisher-Yates shuffle
        for (int j = password.length - 1; j > 0; j--) {
            int k = random.nextInt(j + 1);
            char swap = password[j];
            password[j] = password[k];
            password[k] = swap;
        }
        return new String(password);
    }

    private char pick(String set) {
        return set.charAt(random.nextInt(set.length()));
    }
}
