# Password Manager

A local password manager written in Java with JavaFX. Work in progress: storage and login are
rewritten; the interface still uses the default JavaFX styling.

![Vault screen](docs/screenshots/vault.png)

## Security

- Key derivation: PBKDF2-HMAC-SHA256, 600,000 iterations, 16-byte random salt
- Encryption: AES-256-GCM with a new random IV on every save
- The file header is authenticated as GCM associated data
- No password hash is stored. A wrong master password fails GCM tag verification
- Saves are atomic (temp file, fsync, rename). The vault file is `0600`
- Passwords are generated with `SecureRandom`

## Running

Requires JDK 17+ and JavaFX.

```bash
sudo apt install openjdk-21-jdk openjfx
./run.sh
```

The vault is stored in `~/.local/share/password-manager/`. Set `PM_VAULT` to use a different file.
