package passwordmanager.vault;

/** Decryption failed: wrong master password, or the file was modified. */
public final class WrongPasswordException extends Exception {

    private static final long serialVersionUID = 1L;

    public WrongPasswordException() {
        super("Wrong master password");
    }
}
