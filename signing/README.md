# Makoos Android release
Package `ir.makoos.game` uses the upload alias in the encrypted PKCS12 file.
Back up both the private keystore outside Git and its password separately. Never commit the password.
Build with JDK 21 and the Android SDK, from the repository root.

```bash
bash tools/cars.sh
bash gradlew -PunsignedApk :app:assembleRelease
read -rs -p "Keystore password " MAKOOS_PASSWORD
export MAKOOS_PASSWORD
export MAKOOS_KEYSTORE="$HOME/Makoos-release.p12"
bash signing/sign.sh app/build/outputs/apk/release/app-release-unsigned.apk Makoos.apk
unset MAKOOS_PASSWORD
```

The signing script verifies the APK against makoos.pem. Increment versionCode for updates.
For automation set the Actions secrets MAKOOS_KEYSTORE_BASE64 and MAKOOS_PASSWORD in the protected release environment.
Without it CI provides an unsigned build for offline signing. Temporary test signatures are never published as releases.
