# PromptBlock

Native Android prompt-sharing app (Compose, Firebase Authentication + Cloud Firestore). Supports instant URL-safe Base64 links without sign-in and public short links for signed-in authors.

## Configure before production

1. Create a Firebase project and Android app with package name `com.promptblock.app`. Enable **Google** in Authentication and create the Firestore database.
2. Download the Android `google-services.json` into `app/google-services.json` (ignored by Git). Add a Firebase **Web app** to the same project; its web client ID is used by Credential Manager / Google authentication.
3. Set `PUBLIC_WEB_DOMAIN` to `share-your-prompt.com` (host only, without `https://` or a path). The Gradle default and workflow fallback use this value. Configure the Firebase Web app in `web/firebase-config.js` (or the GitHub Actions `FIREBASE_WEB_CONFIG` secret) so browser visitors can resolve `?p=` short links. Shared links use `https://share-your-prompt.com/`.
4. The repository now includes a static web landing page (`index.html`) for encoded `?d=` links and Firestore `?p=` links. Deploy it as a Vercel static project. The Vercel project and `share-your-prompt.com` domain have been added to the connected Vercel account, but DNS still needs to be pointed there; Vercel currently recommends apex A records `216.198.79.1` and `64.29.17.1` (or its alternate `76.76.21.21`) and `cname.vercel-dns.com` as the CNAME target where applicable. Use the exact current records in your Vercel domain settings. Add `/.well-known/assetlinks.json` after you have the release SHA-256 certificate fingerprint.
5. In Firebase project settings, add the Android SHA-1 and SHA-256 fingerprints for your debug and release signing certificates. Google Sign-In requires the corresponding OAuth client configuration. For the Play release, use the Play App Signing certificate fingerprints.
6. Deploy `firestore.rules` to your Firebase project's Firestore database. These rules intentionally restrict writes and list queries to verified owners.

### Android signing

For a locally signed release, create a private keystore and keep it outside Git. Configure signing in your local Gradle setup (or add a signing build type configuration before assembling):

```sh
keytool -genkey -v -keystore promptblock-release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias promptblock
./gradlew assembleDebug
./gradlew assembleRelease
```

Never commit the keystore, passwords, or `google-services.json`. The workflow produces an installable debug APK plus an unsigned release APK. The release APK requires signing before installation/distribution; the workflow does not sign it until a signing configuration and secrets are added.

## Build

Requires JDK 17 and Android SDK Platform 35 / Build Tools. Run `./gradlew assembleDebug` or `./gradlew assembleRelease`; APKs are written to `app/build/outputs/apk/{debug,release}/`. `./gradlew` bootstraps Gradle 8.9 when needed.

## Important behavior and limits

- Instant `?d=` links encode JSON into the URL and therefore contain the prompt in its entirety. Use with care for sensitive content; URL length limits apply. These links can be opened in-app without Firebase.
- Firestore `?p=` links require the app to have Firebase configured. Document IDs are seven URL-safe characters. Public single-document reads are allowed for valid IDs; the web domain must route paths/queries to a compatible landing page for browser visitors.
- Configure Android App Links by hosting `assetlinks.json` with the actual release SHA-256 fingerprint on your chosen domain. The manifest has a verified HTTPS link intent filter.
- The app requests email-verified accounts for owner-only saved prompt operations. To list reliably, verified Google accounts must be used and the Firestore query must satisfy the owner rule.

## CI

`.github/workflows/build-apk.yml` runs Kotlin compilation and Android lint on pushes and pull requests, assembles debug and release APKs, and uploads both as workflow artifacts. Pushing a `v*` tag also creates a GitHub Release with both APK files. The release APK is unsigned unless signing is configured. Optional Actions secrets: `GOOGLE_SERVICES_JSON` (raw Android JSON file contents) and `FIREBASE_WEB_CONFIG` (JavaScript module source exporting `firebaseConfig`). Repository variable: `PUBLIC_WEB_DOMAIN`.
