package passwordmanager.vault;

import java.util.Objects;

/** A saved login. {@code totp} is a 2FA key or otpauth:// URI, or empty. */
public record Entry(String site, String username, String password, String totp) {

    public Entry {
        Objects.requireNonNull(site, "site");
        Objects.requireNonNull(username, "username");
        Objects.requireNonNull(password, "password");
        Objects.requireNonNull(totp, "totp");
    }

    public boolean hasTotp() {
        return !totp.isEmpty();
    }

    // Omits secrets so entries can be logged safely.
    @Override
    public String toString() {
        return "Entry[site=" + site + ", username=" + username + (hasTotp() ? ", 2FA" : "") + "]";
    }
}
