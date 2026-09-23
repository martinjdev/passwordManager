# Password Manager

A local password manager written in Java with JavaFX. Everything is stored in one encrypted file.

![Vault screen](docs/screenshots/vault.png)

<img src="docs/screenshots/unlock.png" width="49%" alt="Unlock screen"> <img src="docs/screenshots/vault-dark.png" width="49%" alt="Vault screen, dark theme">
<img src="docs/screenshots/editor.png" width="49%" alt="Entry editor"> <img src="docs/screenshots/generator.png" width="49%" alt="Password generator">

## Features

- Master password set on first launch; the vault is encrypted with a key derived from it
- Add, edit, delete and search entries
- Passwords are masked until shown; copied passwords are cleared from the clipboard after 30 seconds
- TOTP 2FA codes from a Base32 key or `otpauth://` URI
- Password generator (8 to 64 characters, selectable character sets)
- Locks after 5 minutes of inactivity
- Light and dark themes
- The unlock screen shows a seal generated from the vault's salt, with a dot orbiting it for each entry (shown after the first unlock of a session; the count is never written to disk)

## Security

- Key derivation: PBKDF2-HMAC-SHA256, 600,000 iterations, 16-byte random salt
- Encryption: AES-256-GCM with a new random IV on every save
- The file header (version, iteration count, salt, IV) is authenticated as GCM associated data
- No password hash is stored. A wrong master password fails GCM tag verification
- Saves are atomic (temp file, fsync, rename). The vault file is `0600` in a `0700` directory
- Passwords are generated with `SecureRandom`
- Only the JDK's built-in crypto is used, no third-party dependencies

Limitations:

- Decrypted entries are Java strings, which can't be reliably wiped from memory
- PBKDF2 is used instead of Argon2id because it ships with the JDK
- 2FA keys are stored in the same vault as the passwords, so unlocking the vault gives access to both factors
- No master password change or export yet

### File format

```
offset  size  field
0       4     magic "PMV2" (PMV1 files are read and upgraded on the next save)
4       4     PBKDF2 iteration count, big-endian
8       16    salt
24      12    IV
36      ...   AES-256-GCM ciphertext and 16-byte tag
```

The plaintext is an entry count followed by site, username, password and 2FA key for each entry, written with `DataOutputStream`.

## Running

Requires JDK 17+ and JavaFX.

```bash
sudo apt install openjdk-21-jdk openjfx   # or download the JavaFX SDK from gluonhq.com into ~
./run.sh
```

`run.sh` locates JavaFX, compiles the module and starts the app. It also links `javafx-lib/` to the JavaFX it found, which the Eclipse/VS Code `.classpath` uses.

The vault is stored in `~/.local/share/password-manager/` on Linux, `%APPDATA%\PasswordManager` on Windows and `~/Library/Application Support/PasswordManager` on macOS. Set `PM_VAULT` to use a different file:

```bash
PM_VAULT=/tmp/test.dat ./run.sh
```

## Layout

```
src/passwordmanager/
  Main.java
  vault/       encryption and file storage
  twofactor/   TOTP
  generator/   password generation
  ui/          FXML views, controllers, styles, fonts
```

## History

Originally a sophomore-year project that stored passwords with a substitution cipher and a hard-coded login. This version replaces the storage and login with proper key derivation and authenticated encryption, and redesigns the UI.

Fonts: Atkinson Hyperlegible and Atkinson Hyperlegible Mono, SIL Open Font License (see `src/passwordmanager/ui/fonts/`).
