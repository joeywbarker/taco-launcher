# Release signing

Taco Launcher is signed with the release key created on November 24, 2026.

- Certificate subject: CN=Taco Launcher
- SHA-256 fingerprint: 54:D5:34:98:13:70:11:61:A2:8E:E7:9D:A5:1D:01:84:DF:49:A8:74:80:41:65:3C:69:26:F2:05:41:92:FF:73
- Key alias: taco
- Store format: PKCS12 (build.gradle.kts sets storeType explicitly)

The key file and its password live with Joey, as two files:

- `RELEASE_KEYSTORE_B64.txt` (the key store, base64 encoded)
- `RELEASE_KEYSTORE_PASSWORD.txt` (the key password)

Copies are kept in phone storage and in Google Drive. The same two values are
stored in this repo's Actions secrets (`RELEASE_KEYSTORE_B64` and
`RELEASE_KEYSTORE_PASSWORD`), which is what CI signs with. If the secrets are
ever lost, restore them from Joey's files, do not generate a new key: a new
key would break updates for every existing install.

History note: builds from December 3 to December 27, 2026 were signed with a
different certificate (CN=Joey Erickson, fingerprint 47:E1:71:1B...) whose key
file was lost. On December 27, 2026 the secrets were switched back to the
November 24 key above, the one Joey holds. Installs from before that date need
one uninstall and reinstall to move onto this key.
