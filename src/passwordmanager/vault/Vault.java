package passwordmanager.vault;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import javax.crypto.AEADBadTagException;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Encrypted password vault stored in a single file.
 *
 * <p>Key: PBKDF2-HMAC-SHA256 over the master password. Data: AES-256-GCM. No password hash is
 * stored; a wrong password produces a wrong key and decryption fails the GCM tag check.
 *
 * <pre>
 * Layout (big-endian):
 *   magic       4   "PMV2" (PMV1 = no 2FA field, read-only, upgraded on next save)
 *   iterations  4   PBKDF2 iterations
 *   salt        16  set once at creation
 *   iv          12  new on every save
 *   ciphertext  ..  includes the 16-byte GCM tag
 * </pre>
 *
 * The header is passed as GCM associated data, so any change to it is detected.
 */
public final class Vault {

    // OWASP recommendation for PBKDF2-HMAC-SHA256
    public static final int ITERATIONS = 600_000;

    private static final byte[] MAGIC = {'P', 'M', 'V', '2'};
    private static final byte[] MAGIC_V1 = {'P', 'M', 'V', '1'};
    private static final int SALT_BYTES = 16;
    private static final int IV_BYTES = 12;
    private static final int KEY_BITS = 256;
    private static final int TAG_BITS = 128;
    private static final int HEADER_BYTES = MAGIC.length + Integer.BYTES + SALT_BYTES + IV_BYTES;
    // The header is parsed before it is authenticated, so bound the iteration count.
    private static final int MIN_ITERATIONS = 100_000;
    private static final int MAX_ITERATIONS = 10_000_000;
    private static final int MAX_ENTRIES = 100_000;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final Path file;
    private final byte[] salt;
    private final int iterations;
    private SecretKey key;
    private List<Entry> entries;

    private Vault(Path file, byte[] salt, int iterations, SecretKey key, List<Entry> entries) {
        this.file = file;
        this.salt = salt;
        this.iterations = iterations;
        this.key = key;
        this.entries = List.copyOf(entries);
    }

    public static byte[] newSalt() {
        byte[] salt = new byte[SALT_BYTES];
        RANDOM.nextBytes(salt);
        return salt;
    }

    /** Creates an empty vault and returns it unlocked. Slow (key derivation); call off the UI thread. */
    public static Vault create(Path file, char[] masterPassword, byte[] salt) throws IOException {
        if (salt.length != SALT_BYTES) {
            throw new IllegalArgumentException("Salt must be " + SALT_BYTES + " bytes");
        }
        if (Files.exists(file)) {
            throw new FileAlreadyExistsException(file.toString());
        }
        Vault vault = new Vault(file, salt.clone(), ITERATIONS,
                deriveKey(masterPassword, salt, ITERATIONS), List.of());
        vault.write(vault.entries);
        return vault;
    }

    /** Slow (key derivation); call off the UI thread. */
    public static Vault unlock(Path file, char[] masterPassword) throws IOException, WrongPasswordException {
        byte[] data = Files.readAllBytes(file);
        Header header = Header.parse(data);
        SecretKey key = deriveKey(masterPassword, header.salt(), header.iterations());
        byte[] plaintext;
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, header.iv()));
            cipher.updateAAD(data, 0, HEADER_BYTES);
            plaintext = cipher.doFinal(data, HEADER_BYTES, data.length - HEADER_BYTES);
        } catch (AEADBadTagException e) {
            throw new WrongPasswordException();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("AES-GCM is unavailable", e);
        }
        try {
            return new Vault(file, header.salt(), header.iterations(), key, decodeEntries(plaintext, header.version()));
        } finally {
            Arrays.fill(plaintext, (byte) 0);
        }
    }

    /** Reads the salt from the header without unlocking. */
    public static byte[] readSalt(Path file) throws IOException {
        byte[] start;
        try (var in = Files.newInputStream(file)) {
            start = in.readNBytes(HEADER_BYTES + TAG_BITS / 8);
        }
        return Header.parse(start).salt();
    }

    public byte[] salt() {
        return salt.clone();
    }

    public List<Entry> entries() {
        requireUnlocked();
        return entries;
    }

    public void add(Entry entry) throws IOException {
        List<Entry> next = new ArrayList<>(entries());
        next.add(entry);
        commit(next);
    }

    public void replace(Entry existing, Entry updated) throws IOException {
        List<Entry> next = new ArrayList<>(entries());
        int index = next.indexOf(existing);
        if (index < 0) {
            throw new IllegalArgumentException("Entry not found");
        }
        next.set(index, updated);
        commit(next);
    }

    public void remove(Entry entry) throws IOException {
        List<Entry> next = new ArrayList<>(entries());
        if (!next.remove(entry)) {
            throw new IllegalArgumentException("Entry not found");
        }
        commit(next);
    }

    /** Drops the key and decrypted entries. The instance is unusable afterwards. */
    public void lock() {
        key = null;
        entries = List.of();
    }

    // Write to disk before updating memory so a failed save changes nothing.
    private void commit(List<Entry> next) throws IOException {
        write(next);
        entries = List.copyOf(next);
    }

    private void write(List<Entry> toSave) throws IOException {
        requireUnlocked();
        byte[] iv = new byte[IV_BYTES];
        RANDOM.nextBytes(iv);
        byte[] header = ByteBuffer.allocate(HEADER_BYTES)
                .put(MAGIC).putInt(iterations).put(salt).put(iv).array();
        byte[] plaintext = encodeEntries(toSave);
        byte[] ciphertext;
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
            cipher.updateAAD(header);
            ciphertext = cipher.doFinal(plaintext);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("AES-GCM is unavailable", e);
        } finally {
            Arrays.fill(plaintext, (byte) 0);
        }
        writeAtomically(header, ciphertext);
    }

    // Temp file + fsync + atomic rename, so a crash mid-save leaves the old vault intact.
    private void writeAtomically(byte[] header, byte[] ciphertext) throws IOException {
        Path dir = file.toAbsolutePath().getParent();
        if (FileSystems.getDefault().supportedFileAttributeViews().contains("posix")) {
            Files.createDirectories(dir, PosixFilePermissions.asFileAttribute(
                    PosixFilePermissions.fromString("rwx------")));
        } else {
            Files.createDirectories(dir);
        }
        // createTempFile uses mode 0600 on POSIX systems.
        Path temp = Files.createTempFile(dir, ".vault-", ".tmp");
        try {
            try (FileChannel channel = FileChannel.open(temp, StandardOpenOption.WRITE)) {
                for (ByteBuffer buffer : new ByteBuffer[] {ByteBuffer.wrap(header), ByteBuffer.wrap(ciphertext)}) {
                    while (buffer.hasRemaining()) {
                        channel.write(buffer);
                    }
                }
                channel.force(true);
            }
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    private void requireUnlocked() {
        if (key == null) {
            throw new IllegalStateException("The vault is locked");
        }
    }

    private static SecretKey deriveKey(char[] password, byte[] salt, int iterations) {
        PBEKeySpec spec = new PBEKeySpec(password, salt, iterations, KEY_BITS);
        try {
            byte[] raw = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
            try {
                return new SecretKeySpec(raw, "AES");
            } finally {
                Arrays.fill(raw, (byte) 0);
            }
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("PBKDF2WithHmacSHA256 is unavailable", e);
        } finally {
            spec.clearPassword();
        }
    }

    private static byte[] encodeEntries(List<Entry> entries) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(bytes)) {
            out.writeInt(entries.size());
            for (Entry entry : entries) {
                out.writeUTF(entry.site());
                out.writeUTF(entry.username());
                out.writeUTF(entry.password());
                out.writeUTF(entry.totp());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e); // writeUTF fails on fields over 64 KB
        }
        return bytes.toByteArray();
    }

    private static List<Entry> decodeEntries(byte[] plaintext, int version) throws IOException {
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(plaintext))) {
            int count = in.readInt();
            if (count < 0 || count > MAX_ENTRIES) {
                throw new IOException("Corrupt vault data");
            }
            List<Entry> entries = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                entries.add(new Entry(in.readUTF(), in.readUTF(), in.readUTF(), version >= 2 ? in.readUTF() : ""));
            }
            return entries;
        }
    }

    private record Header(int version, int iterations, byte[] salt, byte[] iv) {

        static Header parse(byte[] data) throws IOException {
            byte[] magic = Arrays.copyOf(data, MAGIC.length);
            int version = Arrays.equals(magic, MAGIC) ? 2 : Arrays.equals(magic, MAGIC_V1) ? 1 : 0;
            if (data.length < HEADER_BYTES + TAG_BITS / 8 || version == 0) {
                throw new IOException("Unrecognized vault file");
            }
            ByteBuffer buffer = ByteBuffer.wrap(data, MAGIC.length, HEADER_BYTES - MAGIC.length);
            int iterations = buffer.getInt();
            if (iterations < MIN_ITERATIONS || iterations > MAX_ITERATIONS) {
                throw new IOException("Unrecognized vault file");
            }
            byte[] salt = new byte[SALT_BYTES];
            byte[] iv = new byte[IV_BYTES];
            buffer.get(salt).get(iv);
            return new Header(version, iterations, salt, iv);
        }
    }
}
