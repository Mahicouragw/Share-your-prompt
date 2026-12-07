# PromptBlock

Native Android prompt-sharing app (Compose, Firebase Authentication + Cloud Firestore). Supports instant URL-safe Base64 links without sign-in and public short links for signed-in authors.

## Configure before production

1. Create a Firebase project and Android app with package name `com.promptblock.app`. Enable **Google** in Authentication and create the Firestore database.
2. Download the Android `google-services.json` into `app/google-services.json` (ignored by Git). Add a Firebase **Web app** to the same project; its web client ID is used by Credential Manager / Google authentication.
3. Set the public HTTPS domain. For a local build use `./gradlew assembleDebug -PPUBLIC_WEB_DOMAIN=prompts.example.com`. The domain value is the host only, without scheme or path. Update the `PUBLIC_WEB_DOMAIN` GitHub Actions repository variable for CI. Shared URLs use `https://<domain>/`.
4. Publish the app's website / link landing host and `/.well-known/assetlinks.json` containing your Android package name and the release signing certificate SHA-256 fingerprint. A web site or redirect handler must also serve URLs and decode `?d=` links; this repository contains the Android client, not a web deployment.
5. In Firebase project settings, add the Android SHA-1 and SHA-256 fingerprints for your debug and release signing certificates. Google Sign-In requires the corresponding OAuth client configuration. For the Play release, use the Play App Signing certificate fingerprints.
6. Deploy `firestore.rules` to your Firebase project's Firestore database. These rules intentionally restrict writes and list queries to verified owners.

### Android signing

For a locally signed release, create a private keystore and keep it outside Git. Configure signing in your local Gradle setup (or add a signing build type configuration before assembling):

```sh
keytool -genkey -v -keystore promptblock-release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias promptblock
./gradlew assembleDebug
./gradlew assembleRelease
```

Never commit the keystore, passwords, or `google-services.json`. For CI release signing, store the base64 keystore as a GitHub Actions secret along with `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, and `ANDROID_KEY_PASSWORD`, then add a signing step/configuration. The current workflow intentionally publishes an unsigned debug APK artifact; release signing is not silently configured.

## Build

Requires JDK 17 and Android SDK Platform 35 / Build Tools. Run `./gradlew assembleDebug` or `./gradlew assembleRelease`; APKs are written to `app/build/outputs/apk/{debug,release}/`. `./gradlew` bootstraps Gradle 8.9 when needed.

## Important behavior and limits

- Instant `?d=` links encode JSON into the URL and therefore contain the prompt in its entirety. Use with care for sensitive content; URL length limits apply. These links can be opened in-app without Firebase.
- Firestore `?p=` links require the app to have Firebase configured. Document IDs are seven URL-safe characters. Public single-document reads are allowed for valid IDs; the web domain must route paths/queries to a compatible landing page for browser visitors.
- Configure Android App Links by hosting `assetlinks.json` with the actual release SHA-256 fingerprint on your chosen domain. The manifest has a verified HTTPS link intent filter.
- The app requests email-verified accounts for owner-only saved prompt operations. To list reliably, verified Google accounts must be used and the Firestore query must satisfy the owner rule.

## CI

`.github/workflows/build-apk.yml` runs Kotlin compilation and Android lint on pushes and pull requests, assembles a debug APK, and uploads it as `promptblock-debug-apk`. Optionally store the raw `google-services.json` contents in the `GOOGLE_SERVICES_JSON` Actions secret and set the `PUBLIC_WEB_DOMAIN` repository variable.
