package passwordmanager.vault;

import java.util.Objects;

/** A saved login. */
public record Entry(String site, String username, String password) {

    public Entry {
        Objects.requireNonNull(site, "site");
        Objects.requireNonNull(username, "username");
        Objects.requireNonNull(password, "password");
    }

    // Omits the password so entries can be logged safely.
    @Override
    public String toString() {
        return "Entry[site=" + site + ", username=" + username + "]";
    }
}
