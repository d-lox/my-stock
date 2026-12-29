# My Stock

Android app project (`applicationId`: `com.mystock.app`).

## Release signing (GitHub Actions)

Release builds are signed using a permanent, upgrade-safe release key stored only in GitHub Actions Secrets (never in git):

- **Workflow:** [`.github/workflows/android.yml`](.github/workflows/android.yml)
- **Guide:** [`docs/RELEASE_SIGNING.md`](docs/RELEASE_SIGNING.md)
- **Keystore generator script:** [`scripts/generate-release-keystore.sh`](scripts/generate-release-keystore.sh)

Required repository secrets (**Settings -> Secrets and variables -> Actions**):

- `RELEASE_KEYSTORE_BASE64`
- `RELEASE_STORE_PASSWORD`
- `RELEASE_KEY_ALIAS`
- `RELEASE_KEY_PASSWORD`

> Never commit `.jks`, `.keystore`, `.p12`, `keystore.properties`, Base64 keystores, or passwords to this repository. Back up your release keystore offline so future updates to `com.mystock.app` keep the same signature.
