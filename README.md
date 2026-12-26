# Immich Android TV

Immich is a self hosted backup solution for photos and videos. Current features include:

- Upload and view videos and photos
- Auto backup when the app is opened
- Selective album(s) for backup
- Multi-user support
- Album and Shared albums

More info here: https://github.com/immich-app/immich

## Compatibility

This app is compatible with Immich server **v3.0.0 and newer**. Immich 3.0.0 introduced several
breaking API changes (album asset loading via `search/metadata`, search visibility defaults,
error response format); this app has been adapted accordingly. No additional API key permissions
are required for v3 compared to earlier versions — the existing `asset.read`/`album.read`
permissions listed below already cover the endpoints this app uses.

This Android TV app will allow you to view those uploaded photos and videos. Current features
include:

| Features                                                                       | Status       |
|:-------------------------------------------------------------------------------|--------------|
| Sign in by phone with OAuth (via https://github.com/giejay/Immich-Android-TV-Authentication) | Done         |
| Sign in by entering API key                                                    | Done         |
| Demo environment                                                               | Done         |
| Album fetching + Lazy loading                                                  | Done         |
| Showing the photos inside an album                                             | Done         |
| Showing people, random, recent or seasonal photos                              | Done         |
| Slideshow of the photos and videos with a configured interval                  | Done         |
| Setting the app as the screensaver                                             | Done         |
| Setting the albums to show in the screensaver                                  | Done         |
| Configure the interval of the screensaver                                      | Done         |
| Add generic sorting of albums and photos                                       | Done         |
| Add sorting for specific album (select last item in row and press right again) | Done         |
| Showing the 4K thumbnail instead of the full image to speed up loading         | Done         |
| Showing the EXIF data and improving the slideshow view                         | Done         |
| Configure whether to play sound with videos                                    | Done         |
| Smarter merging of portrait photos (same people, same date, same city)         | Todo         |
| Add transitions to slideshow                                                   | Done         |
| Add places/tags view                                                           | Todo         |
| Add background media playing info to screensaver                               | Todo         |
| Casting capabilities                                                           | Out of scope |
| Search photos and videos by context, file name, description, path, or OCR      | Done         |
| Searching in and for albums                                                    | Todo         |
| Dependency injection with Hilt/Dagger                                          | Todo         |

## Signing in

### Phone sign-in with OAuth (recommended)

Choose **Sign in by phone** on the TV and scan the QR code with your phone. The
companion server ([Immich-Android-TV-Authentication](https://github.com/giejay/Immich-Android-TV-Authentication))
sends your phone through Immich's own OAuth endpoints to your identity provider (IdP, e.g.
Authentik/Keycloak); after you sign in there, the companion uses the resulting Immich session
**once** to create a scoped API key for this TV (`ImmichAndroidTV-<model>-<code>`, permissions
below), logs the session out, and hands the key to the TV. Your password is never entered on
the companion in this flow, no session token is stored on the TV, and re-signing-in deletes
the previously minted companion key. If the stored key is revoked in Immich, the app notices
at startup and returns to the sign-in chooser.

> **Requires the companion update:** the QR code deep-links to the companion's
> `/oauth` page, which older companion deployments do not have — phone sign-in
> fails there until the companion (Immich-Android-TV-Authentication) is updated.

Setup (admin, once):

1. **Enable OAuth in Immich**: Administration → Settings → OAuth. Create an OAuth/OpenID
   client for Immich in your IdP first, then enter its client ID/secret and issuer URL there
   (scope `openid email profile` is the default). See Immich's own OAuth documentation for
   IdP-specific details.
2. **Register the companion callback at the IdP**: on the same IdP client, register exactly
   one redirect URI: `https://<companion-host>/oauth/callback`. It is fixed — it does not vary
   per TV or per Immich server.
3. **Deploy the companion**: run [Immich-Android-TV-Authentication](https://github.com/giejay/Immich-Android-TV-Authentication)
   (Docker image listens on port 5000), reachable over **HTTPS** from your phone, and able to
   reach your Immich server at the URL users enter on its page. Set its `API_KEY` environment
   variable to a secret of your choice, and `COMPANION_PUBLIC_URL=https://<companion-host>` if
   it sits behind a proxy that does not forward the public scheme/host. Full details are in
   that repo's README.
4. **Build the TV app against it**: in `app/src/main/res/values/strings-other.xml` (copied from
   `app/strings_other.xml.example`), set `authentication_url` to the companion's base URL
   **with trailing slash** (e.g. `https://auth.example.com/`) and `api_key` to the same secret
   as the companion's `API_KEY` — the TV sends it as `x-api-key` when talking to the companion.

Then, on the TV: **Sign in by phone** → scan the QR → on the phone, enter your Immich
server URL and complete the IdP sign-in. This requires OAuth to be enabled on that Immich
server.

### Fallbacks

- **Password by phone**: the companion's username form signs in to your Immich server with
  email/password and mints the same scoped key. Your password transits the companion server,
  so prefer OAuth where available; this path also cannot work when the admin disabled
  password login or the account is OAuth-only.
- **Manual API key**: create an API key in the Immich web UI with the permissions below and
  enter server URL + key on the TV (no companion involved).
- **Demo mode**: built-in demo server, nothing to configure.

## Required API Permissions

With phone OAuth sign-in the minted key already carries exactly these permissions; you only
need to grant them yourself for manual API-key sign-in. When setting up your API key in
Immich, make sure to grant the following permissions for the app to function properly:

> **Sync:** the source of truth is the frozen list in
> [`docs/architecture/oauth-scoped-pat/permission-audit.md`](docs/architecture/oauth-scoped-pat/permission-audit.md).
> This README list is maintained by hand from it; copies of the same list live in the
> companion's `TV_API_KEY_PERMISSIONS` (`app.js` in the Authentication repo) and the e2e stub
> companion (`e2e/support/companion.ts`). Change the audit first, then update all copies and
> this list together.

- `album.read` - Read album information
- `asset.download` - Download assets for viewing (originals)
- `asset.read` - Read asset metadata (search, timeline, folders)
- `asset.update` - Toggle favorites (the app's only write permission)
- `asset.view` - View assets (thumbnails, video playback)
- `folder.read` - Read folder information
- `map.read` - Read map markers (Places)
- `memory.read` - Read memory/moment data
- `partner.read` - Read partner sharing data
- `person.read` - Read person/people data
- `person.statistics` - Read person photo counts

## Screenshots

|   |   |   |
|:-:|:-:|:-:|
| ![Bento home](/screenshots/play-store-tv/01-home.png?raw=true "Bento home") | ![Albums](/screenshots/play-store-tv/02-albums.png?raw=true "Albums") | ![Album details](/screenshots/play-store-tv/03-album-details.png?raw=true "Album details") |
| ![Slideshow](/screenshots/play-store-tv/04-slideshow.png?raw=true "Slideshow") | ![Photo details](/screenshots/play-store-tv/05-photo-details.png?raw=true "Photo details") | ![Overlay editor](/screenshots/play-store-tv/overlay-editor.png?raw=true "Overlay editor") |
| ![Photos](/screenshots/play-store-tv/06-photos.png?raw=true "Photos") | ![Folders](/screenshots/play-store-tv/07-folders.png?raw=true "Folders") | ![Settings](/screenshots/play-store-tv/08-settings.png?raw=true "Settings") |

## Build steps

1. Clone project with `git clone --recurse git@github.com:giejay/Immich-Android-TV.git`
2. Create an account at firebase and create a google-services.json file, or
   `cp app/google-services.example app/google-services.json`
3. copy app/strings_other.xml.example to app/src/main/res/values/strings-other.xml and modify
   the address and API keys for your demo server. For phone sign-in, `authentication_url` must
   point at your companion server (see [Signing in](#signing-in)) with a trailing slash, and
   `api_key` must match the companion's `API_KEY`.
4. Build apk with `./gradlew assembleRelease`


## Contributing & Pull Requests

Contributions are very welcome! Before opening a PR, please read [AGENTS.md](AGENTS.md) for the codebase conventions and keep the following expectations in mind:

- **AI-assisted coding is fine, vibe-coding is not.** I use AI myself to write code, so you are welcome to use it too — as long as you actually read, review, and understand every line you submit and can explain it during review.
- **Run it locally first.** Build and run the app locally at least once (on an Android TV emulator or physical device) to verify your change works end-to-end.
- **Tests are required for every feature and bug fix:**
  - **Unit tests** (plain JVM JUnit tests and/or Robolectric tests) covering the new behavior or fix.
  - **End-to-end tests** in [`e2e/`](e2e/README.md) covering the feature or fix.
- **Everything must be green before opening the PR.** Run `./gradlew assembleDebug test detekt` and the `e2e/` suite locally, verify they pass, and add screenshots you made yourself (PNG) of every changed behaviour or bug fix to the PR description, uploaded to the `pr-screenshots` branch and linked by blob URL (see [AGENTS.md](AGENTS.md#pr-screenshots)).

## Support the project

You can support the project in several ways. The first one is by creating nice descriptive bug
reports if you find any: https://github.com/giejay/Immich-Android-TV/issues/new/choose.
<br><br>Even better is creating a PR: https://github.com/giejay/Immich-Android-TV/pulls.
<br><br>
Lastly, if you feel this Android TV app is a useful addition to the already great Immich app, you
might consider buying me a coffee or a beer:

[!["Buy Me A Coffee"](https://www.buymeacoffee.com/assets/img/custom_images/orange_img.png)](https://www.buymeacoffee.com/giejay)

## FAQ

#### I'n not able to set the app as a screensaver

1. Enable development mode on the device (click the build number or "Android TV OS Build" 7 times in
   the System->About settings).
2. Go to System -> Developer Options and enable USB Debugging.
3. If you don't have ADB installed on your PC, follow these
   instructions: https://www.xda-developers.com/install-adb-windows-macos-linux/
4. After downloading/installing ADB on the PC, connect to the device using it's IP: adb connect
   192.168.xx.xx.
5. If you have an Amazon Fire TV, first execute this command and reboot after: 'adb shell settings put secure amazon_ambient_enabled 0'
6. Execute the following command: 'adb shell settings put secure
   screensaver_components nl.giejay.android.tv.immich/.screensaver.ScreenSaverService'
7. Done!
