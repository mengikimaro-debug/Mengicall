# MengiCall

Modern Android Phone & Contacts app built with Kotlin, Jetpack Compose, Material 3, Android Telecom (`InCallService` + `CallScreeningService`), Room, and Firebase Cloud Backup.

- **Application ID:** `com.aistudio.mengicall.vkwzqx`
- **Min SDK:** Android 7.0 (API 24)
- **Target / Compile SDK:** Android 16 (API 36 / 36.1)
- **Build Toolchain:** Gradle 9.3.1, AGP 9.1.1, JDK 21

---

## Mwongozo wa Kufanya Release kwenye GitHub (Step-by-Step)

Mradi huu tayari una mfumo kamili wa **GitHub Actions** (`.github/workflows/android-release.yml` na `.github/workflows/android-ci.yml`) unaotengeneza **Signed Release APK** na **Play Store AAB** kiotomatiki bila kufeli.

### 1. Weka Code kwenye GitHub
Push mradi huu kwenye repository yako ya GitHub (kupitia AI Studio **Push to GitHub** au `git push`).

### 2. (Hiari lakini Muhimu kwa Google Play) Weka Upload Keystore Secrets
Ikiwa utaweka app kwenye **Google Play Store** au unataka updates za baadaye zitumie saini moja ya kudumu:

1. Tengeneza keystore yako mara moja kwenye kompyuta (hakikisha `-alias upload` inabaki kama ilivyo):
   ```bash
   keytool -genkeypair -v \
     -keystore my-upload-key.jks \
     -alias upload \
     -keyalg RSA \
     -keysize 2048 \
     -validity 10000
   ```
2. Badilisha keystore kuwa Base64:
   ```bash
   base64 -w 0 my-upload-key.jks > keystore.b64
   ```
   *(Kwenye macOS tumia `base64 -i my-upload-key.jks | tr -d '\n' > keystore.b64`)*
3. Kwenye GitHub repo yako, nenda **Settings -> Secrets and variables -> Actions -> New repository secret** na weka hizi 3:
   - `KEYSTORE_BASE64` — maudhui yote ya `keystore.b64`
   - `STORE_PASSWORD` — password ya keystore yako
   - `KEY_PASSWORD` — password ya key alias `upload`

> **Kumbuka:** Usipoweka secrets hizi bado, Release **HAITAFELI** — GitHub Actions itatengeneza keystore ya muda kiotomatiki na kukupatia APK + AAB zilizo tayari kusakinishwa. **Usiweke faili la `.jks` ndani ya GitHub** (tayari limezuiwa kwenye `.gitignore`).

### 3. Fanya Release (Njia 2 Rahisi)

#### Njia A: Kupitia GitHub Actions Button (Rahisi Zaidi)
1. Kwenye GitHub, fungua tab ya **Actions**.
2. Chagua **Android Release Build & Publish**.
3. Bonyeza **Run workflow**, andika toleo (mfano `1.0.0`), kisha bonyeza **Run workflow**.
4. Subiri kama dakika 3–5; faili za **`MengiCall-v1.0.0-release.apk`**, **`MengiCall-v1.0.0-release.aab`**, na **`SHA256SUMS.txt`** zitawekwa moja kwa moja kwenye sehemu ya **Releases**.

#### Njia B: Kupitia Git Tag au GitHub Releases Page
Tengeneza tag inayoanza na `v` (mfano `v1.0.0`):
```bash
git tag v1.0.0
git push origin v1.0.0
```
Au fungua **Releases -> Draft a new release**, weka tag `v1.0.0`, kisha bonyeza **Publish release**. GitHub Actions itaunganisha faili za APK, AAB, na SHA-256 kiotomatiki kwenye Release hiyo.

### 4. Mfumo wa Automatic Update & Auto-Install ndani ya App
- Kila APK inayotengenezwa na GitHub Actions inajua repository yako ya GitHub kiotomatiki (`BuildConfig.GITHUB_REPO`).
- Mara tu unapotoa Release mpya kwenye GitHub (mfano `v1.0.1`), MengiCall inakagua kiotomatiki, inapakua APK mpya, inathibitisha `SHA256SUMS.txt`, na kuanzisha Android `PackageInstaller` yenyewe (kwenye Android 12+ inatumia `USER_ACTION_NOT_REQUIRED` kwa self-update ya moja kwa moja baada ya kuruhusu **"Allow from this source"** mara moja).
- **Muhimu:** Hakikisha umeweka secrets tatu (`KEYSTORE_BASE64`, `STORE_PASSWORD`, `KEY_PASSWORD`) kwenye GitHub ili toleo jipya liwe na saini moja na toleo la zamani na kuji-install juu yake bila kukataliwa na Android.

---

## Building Locally

```bash
export KEYSTORE_PATH=/path/to/my-upload-key.jks
export STORE_PASSWORD=your_store_password
export KEY_PASSWORD=your_key_password

gradle :app:assembleRelease :app:bundleRelease -PversionName=1.0.0 -PversionCode=1
```

Outputs:
- APK: `app/build/outputs/apk/release/app-release.apk`
- AAB: `app/build/outputs/bundle/release/app-release.aab`
