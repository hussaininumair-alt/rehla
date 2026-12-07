# Rehla landing page

Static site in this folder, deployed to GitHub Pages by `.github/workflows/pages.yml`.
It reads GitHub Releases in the browser, so the download button, version, size, checksum
and "What's new" update themselves whenever a release is published. No redeploy needed.

Preview locally:

```
python3 -m http.server -d site 8000
```

## One-time setup

### 1. Turn on GitHub Pages
Repository **Settings → Pages → Build and deployment → Source: GitHub Actions**.
After the next push to `main` that touches `site/`, the page is live at
`https://hussaininumair-alt.github.io/rehla/` (or run the *Deploy landing page* workflow by hand).

### 2. Create the release signing key (keep it forever)
Android only installs an update over an existing app if both are signed with the **same key**.
Make one key and never lose it: if it is lost, users must uninstall (and lose their downloads) to update.

```
keytool -genkeypair -v -keystore rehla-release.jks -alias rehla -keyalg RSA -keysize 4096 -validity 36500
```

Back up `rehla-release.jks` and its passwords somewhere safe (a password manager). Do not commit it.

### 3. Add the repository secrets
**Settings → Secrets and variables → Actions → New repository secret**:

| Secret | Value |
|---|---|
| `REHLA_KEYSTORE_BASE64` | output of `base64 -w0 rehla-release.jks` (macOS: `base64 -i rehla-release.jks`) |
| `REHLA_KEYSTORE_PASSWORD` | the keystore password |
| `REHLA_KEY_ALIAS` | `rehla` |
| `REHLA_KEY_PASSWORD` | the key password (same as the keystore password unless you chose otherwise) |

## Publishing a release

```
git tag v0.2.0
git push origin v0.2.0
```

`.github/workflows/release.yml` builds a signed, optimised APK, names it `Rehla.apk`, and creates
the GitHub Release with notes generated from the commits plus a SHA-256 checksum. Edit the notes
on GitHub afterwards if you want friendlier wording: the page shows whatever is there.

- A tag with a hyphen (`v0.3.0-beta.1`) is published as a pre-release and shown as *Beta*.
  The big download button prefers the newest non-beta release.
- `versionCode` is `100 + workflow run number`, so it always increases.
- `https://github.com/hussaininumair-alt/rehla/releases/latest/download/Rehla.apk` always points
  at the newest stable APK, which is handy for sharing.

## How people get updates
- **Obtainium** (recommended on the page): users add the GitHub repo URL once and get update
  notifications and one-tap installs.
- **RSS**: `https://github.com/hussaininumair-alt/rehla/releases.atom`
- **GitHub**: Watch → Custom → Releases.
