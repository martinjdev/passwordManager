package passwordmanager.twofactor;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** TOTP codes (RFC 6238) from a Base32 key or an otpauth://totp/ URI. */
public final class Totp {

    private static final String BASE32 = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";

    public record Spec(byte[] secret, int digits, int period, String algorithm) {

        public String codeAt(long epochSeconds) {
            long counter = Math.floorDiv(epochSeconds, period);
            byte[] hash;
            try {
                Mac mac = Mac.getInstance("Hmac" + algorithm);
                mac.init(new SecretKeySpec(secret, "Hmac" + algorithm));
                hash = mac.doFinal(ByteBuffer.allocate(Long.BYTES).putLong(counter).array());
            } catch (GeneralSecurityException e) {
                throw new IllegalStateException("Hmac" + algorithm + " is unavailable", e);
            }
            // Dynamic truncation (RFC 4226 section 5.3)
            int offset = hash[hash.length - 1] & 0x0f;
            int binary = (hash[offset] & 0x7f) << 24
                    | (hash[offset + 1] & 0xff) << 16
                    | (hash[offset + 2] & 0xff) << 8
                    | (hash[offset + 3] & 0xff);
            int code = binary % (int) Math.pow(10, digits);
            return String.format("%0" + digits + "d", code);
        }

        public int secondsLeft(long epochSeconds) {
            return period - (int) Math.floorMod(epochSeconds, (long) period);
        }
    }

    private Totp() {
    }

    /** @throws IllegalArgumentException if the key or URI is invalid */
    public static Spec parse(String keyOrLink) {
        String text = keyOrLink.strip();
        if (text.regionMatches(true, 0, "otpauth://", 0, 10)) {
            return parseLink(text);
        }
        return new Spec(decodeBase32(text), 6, 30, "SHA1");
    }

    private static Spec parseLink(String link) {
        URI uri;
        try {
            uri = new URI(link);
        } catch (Exception e) {
            throw new IllegalArgumentException("Invalid otpauth URI");
        }
        if (!"totp".equalsIgnoreCase(uri.getHost())) {
            throw new IllegalArgumentException("Only TOTP is supported");
        }
        Map<String, String> query = new HashMap<>();
        String raw = uri.getRawQuery();
        if (raw != null) {
            for (String pair : raw.split("&")) {
                int eq = pair.indexOf('=');
                if (eq > 0) {
                    query.put(pair.substring(0, eq).toLowerCase(Locale.ROOT),
                            URLDecoder.decode(pair.substring(eq + 1), StandardCharsets.UTF_8));
                }
            }
        }
        String secret = query.get("secret");
        if (secret == null || secret.isBlank()) {
            throw new IllegalArgumentException("otpauth URI has no secret");
        }
        int digits = parseNumber(query.getOrDefault("digits", "6"), 6, 8, "digits");
        int period = parseNumber(query.getOrDefault("period", "30"), 1, 300, "period");
        String algorithm = query.getOrDefault("algorithm", "SHA1").toUpperCase(Locale.ROOT).replace("-", "");
        if (!algorithm.equals("SHA1") && !algorithm.equals("SHA256") && !algorithm.equals("SHA512")) {
            throw new IllegalArgumentException("Unsupported algorithm: " + algorithm);
        }
        return new Spec(decodeBase32(secret), digits, period, algorithm);
    }

    private static int parseNumber(String value, int min, int max, String name) {
        try {
            int n = Integer.parseInt(value.strip());
            if (n >= min && n <= max) {
                return n;
            }
        } catch (NumberFormatException e) {
            // handled below
        }
        throw new IllegalArgumentException(name + " must be between " + min + " and " + max);
    }

    // RFC 4648 Base32. Ignores case, whitespace, dashes and padding.
    static byte[] decodeBase32(String text) {
        String clean = text.replaceAll("[\\s=-]", "").toUpperCase(Locale.ROOT);
        if (clean.length() < 16) {
            throw new IllegalArgumentException("Key is too short");
        }
        ByteBuffer out = ByteBuffer.allocate(clean.length() * 5 / 8);
        int buffer = 0;
        int bits = 0;
        for (char c : clean.toCharArray()) {
            int value = BASE32.indexOf(c);
            if (value < 0) {
                throw new IllegalArgumentException("Key must be Base32 (A-Z, 2-7)");
            }
            buffer = (buffer << 5) | value;
            bits += 5;
            if (bits >= 8) {
                out.put((byte) (buffer >> (bits - 8)));
                bits -= 8;
                buffer &= (1 << bits) - 1;
            }
        }
        return out.array();
    }
}
