# Official publisher setup
Run from a local checkout with Node.js:
```
node sdk/setup-publisher.mjs
```
This creates a private RSA key in your home directory, outside the repository. Never send the private key in chat, commit it or upload it to a public location. Keep an encrypted backup and restrict filesystem access (on Windows, check the folder ACL). Share only publisher-public.txt and its SHA-256 fingerprint. Use sdk/sign-package.mjs to sign each package and commit only the generated signature files and public key. The loader never trusts a key downloaded alongside a package. Before the first signed auto-update, pin the public key independently, manually install a higher signed version, enable it, opt that add-on into auto-update, and enable the global option. Existing unsigned packages cannot transition silently. Signed automatic updates require same repository, path, signing key, API/runtime, and a subset of the old permissions; the old version is saved and rollback disables automatic installation. This is not a claim that signed code is harmless.
