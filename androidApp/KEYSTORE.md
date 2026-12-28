# Tumpuk release keystore.
#
# The release workflow signs with a keystore passed in as base64 (TUMPUK_KEYSTORE_BASE64) so no
# binary key material lives in git. Create one once, keep it safe, and reuse it forever — Android
# refuses to update an app whose signature changed.
#
#   keytool -genkeypair -v -keystore tumpuk-release.jks -keyalg RSA -keysize 4096 \
#     -validity 10000 -alias tumpuk -storetype PKCS12
#
# Then, in the GitHub repository: Settings → Secrets and variables → Actions
#   TUMPUK_KEYSTORE_BASE64   base64 -w0 tumpuk-release.jks
#   TUMPUK_KEYSTORE_PASSWORD the store password
#   TUMPUK_KEY_ALIAS         tumpuk            (optional, this is the default)
#   TUMPUK_KEY_PASSWORD      key password      (optional, defaults to the store password)
#
# Local release build:
#   TUMPUK_KEYSTORE=$PWD/tumpuk-release.jks TUMPUK_KEYSTORE_PASSWORD=... \
#     ./gradlew :androidApp:assembleRelease
#
# Never commit the .jks file: `.gitignore` already excludes *.jks and *.keystore.
