# MarthaSSH

A small, privacy-focused SSH client for Android.

## Current development status

**0.2.0 — first SSH connection milestone**

- Saved server profiles
- Password authentication
- OpenSSH/PEM private-key import with optional passphrase
- SSHJ-based SSH transport and interactive PTY shell
- SHA-256 host-key fingerprint confirmation on first contact
- Changed host keys are rejected until the user explicitly confirms the replacement
- Local credential encryption using an AES-GCM key held by Android Keystore
- Basic terminal text output, line input, and common control-key shortcuts

## Current terminal limitation

This milestone provides a real remote shell, but it does not yet include a full VT/ANSI terminal emulator. Interactive full-screen programs such as \`vim\`, \`htop\`, and \`mc\`, terminal resize handling, and ANSI color rendering need a dedicated terminal-emulation component and are planned separately.

## Security notes

- Passwords, private keys, and key passphrases are encrypted locally with AES-GCM.
- The encryption key is generated and retained by Android Keystore.
- Host keys are not silently trusted. The app displays the SHA-256 fingerprint and requires explicit confirmation.
- A previously trusted host key changing causes the connection to be rejected until the user reviews and confirms the new fingerprint.
- Android app backup is disabled so encrypted credentials are not restored without their device-bound Keystore key.
- Never commit passwords, private SSH keys, API credentials, signing keys, or other sensitive information to this repository.

## License

MarthaSSH is released under the MIT License. See [LICENSE](LICENSE).
