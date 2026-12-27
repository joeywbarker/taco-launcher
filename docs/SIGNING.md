# Release signing

Taco Launcher is signed with the release key created on December 27, 2026.
This is the only release key. Earlier keys (November 24 and December 3, 2026)
were retired before any Play Store upload and are not used.

- Certificate subject: CN=Joey Barker, L=Brandon, ST=MB, C=CA
- SHA-256 fingerprint: B5:F3:93:99:C0:4C:52:2A:39:AF:4B:10:32:76:3B:5F:B2:32:D9:B2:83:B5:3C:7D:35:D5:D5:69:E3:86:A1:E7
- Key alias: taco
- Store format: PKCS12 (build.gradle.kts sets storeType explicitly)
- Key file: taco-play-key.p12, held by Joey (phone Downloads, plus a Google
  Drive backup). The password is in Joey's password manager.

The same key (base64) and password are stored in this repo's Actions secrets
(`RELEASE_KEYSTORE_B64` and `RELEASE_KEYSTORE_PASSWORD`), which is what CI
signs with. If the secrets are ever lost, restore them from Joey's
taco-play-key.p12 and his password manager. Do not generate a new key: a new
key breaks updates for every existing install.

Note: installs from before December 27, 2026 carry an older signature and
need one uninstall and reinstall to move onto this key. Every update after
that installs over the top.
