# Setting up

## Path A: build in the cloud (no Android tools on your computer)

You need Git and a GitHub account.

1. Create an empty private repository on GitHub. Do not add a README there.
2. In PowerShell, inside the project folder:

```powershell
git remote add origin https://github.com/YOUR-NAME/aveonix.git
git push -u origin main
git push origin v0.1.0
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

## Put it on the phone

Turn on Developer options and USB debugging, connect the cable, then run `.\gradlew.bat :app:installDebug`. Or copy the APK to the phone and open it.

On first launch tap **Allow file access** and switch on access for Aveonix.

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
