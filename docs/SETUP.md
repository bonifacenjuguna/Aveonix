# Setting up

## Install the latest build

1. On GitHub, open **Actions** and choose the latest **CI** run.
2. Download **AveFiles-debug-apk** and unzip it.
3. Install the APK on your phone.

> Each CI run signs with a new debug key, so uninstall the older debug build first.
> Uninstalling erases everything in the vault, so move those files out before you do.

## Path A: build in the cloud (no Android tools on your computer)

You need Git and a GitHub account.

1. Create an empty private repository on GitHub. Do not add a README there.
2. In PowerShell, inside the project folder:

```powershell
git remote add origin https://github.com/YOUR-NAME/avefiles.git
git push -u origin main
git push origin v1.74.0-beta
```

3. The **CI** workflow builds the APK. The **Release** workflow attaches it to a GitHub release for the tag, which is easy to download on the phone.

## Path B: build on your computer

1. Install [Git for Windows](https://git-scm.com/download/win).
2. Install the current [Android Studio](https://developer.android.com/studio). It must support Android Gradle plugin 9.5. It includes a suitable JDK.
3. In **SDK Manager** install Android SDK Platform **37.1** and Build Tools **36** or newer.
4. Open the project folder and let Gradle sync.
5. For PowerShell builds, set Java once, then open a new window:

```powershell
setx JAVA_HOME "C:\Program Files\Android\Android Studio\jbr"
```

```powershell
.\gradlew.bat :app:assembleDebug
```

To run every check that CI runs:

```powershell
.\gradlew.bat projectChecks :core:test :app:lintDebug :app:assembleDebug
```

## Signed release build

Make the key once. It asks for a password and writes `release.jks` and `keystore.properties` into `.avefiles` in your user folder:

```powershell
powershell -ExecutionPolicy Bypass -File tools\make_key.ps1
```

Then build:

```powershell
.\gradlew.bat :app:assembleRelease
```

The APK is in `app\build\outputs\apk\release`. Back up the whole `.avefiles` folder: without that key and password you cannot update the app. CI and the GitHub release still build the debug APK.

## Put it on the phone

Turn on Developer options and USB debugging, connect the cable, then run `.\gradlew.bat :app:installDebug`. Or copy the APK to the phone and open it.

On first launch tap **Allow file access** and switch on access for AveFiles.

## Versions in use

Listed in [gradle/libs.versions.toml](../gradle/libs.versions.toml) and `gradle/wrapper/gradle-wrapper.properties`. Minimum Android 8.0 (API 26), target API 36, compile API 37.1.

## If something fails

| Message | Fix |
|---|---|
| `JAVA_HOME is not set` | Do step 5 and reopen PowerShell |
| `SDK location not found` | Open the project once in Android Studio |
| `licences have not been accepted` | SDK Manager, then accept the licences |
| `gradlew: Permission denied` in CI | `git update-index --chmod=+x gradlew`, commit, push |
| `App not installed` | Uninstall the older debug build first |

## APK size limit

The "APK size" job in CI fails when the unsigned release APK is over the limit. The limit is 10 MB (1 MB = 1,000,000 bytes).

To use another limit without editing code:

1. Open the repository on github.com.
2. Go to Settings, then Secrets and variables, then Actions.
3. Open the Variables tab (not Secrets) and choose New repository variable.
4. Name it `APK_LIMIT_MB`. For the value, type only the number, such as `12` or `9.5`.
5. Run CI again from Actions, then CI, then Run workflow.

The variable overrides the 10. Delete it to go back to 10. To change the built-in number instead, edit the `APK_LIMIT_MB` line in `.github/workflows/ci.yml`.

The job's summary page shows the size, the limit used and the biggest parts.

## What CI shows

- Tests, Lint and APK size write their results on the run's summary page.
- APK size also shows the change since the last good build on main.
- Permissions fails on INTERNET, or on any permission a library adds that the manifest does not declare.
- "All passed" is the one job to require in branch protection.
- A release stops if the tag is not `v` plus `versionName`.
- A release carries the debug APK and the unsigned release APK, each with a SHA-256 file. Sign the unsigned one with your own key before installing it.
