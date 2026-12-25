// Project rules that a compiler cannot see. Run: gradlew projectChecks
tasks.register("projectChecks") {
    group = "verification"
    description = "Version, privacy, design and hygiene rules for Aveonix."
    notCompatibleWithConfigurationCache("Reads the source tree while running.")

    val root = rootDir
    doLast {
        val problems = mutableListOf<String>()
        fun read(path: String): String {
            val file = File(root, path)
            if (!file.isFile) problems += "Missing file: $path"
            return if (file.isFile) file.readText() else ""
        }
        fun sources(path: String) = File(root, path).walkTopDown()
            .filter { it.isFile && (it.extension == "kt" || it.extension == "xml") }.toList()
        fun name(file: File) = file.relativeTo(root).invariantSeparatorsPath

        // 1. One version everywhere.
        val version = Regex("versionName = \"([^\"]+)\"").find(read("app/build.gradle.kts"))?.groupValues?.get(1)
        if (version == null) {
            problems += "versionName not found in app/build.gradle.kts"
        } else {
            val latest = Regex("(?m)^## \\[(\\d[^\\]]*)]").find(read("CHANGELOG.md"))?.groupValues?.get(1)
            if (latest != version) problems += "CHANGELOG.md starts at $latest, app is $version"
            for (path in listOf("ROADMAP.md", "README.md", "docs/NEW_CHAT_PROMPT.txt")) {
                if (!read(path).contains("Current version: $version")) {
                    problems += "$path does not say 'Current version: $version'"
                }
            }
        }

        // 2. Privacy: no permission arrives unnoticed.
        val allowed = setOf(
            "android.permission.FOREGROUND_SERVICE",
            "android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK",
            "android.permission.MANAGE_EXTERNAL_STORAGE",
            "android.permission.READ_EXTERNAL_STORAGE",
            "android.permission.USE_BIOMETRIC",
            "android.permission.WRITE_EXTERNAL_STORAGE",
            "android.permission.QUERY_ALL_PACKAGES",
            // Voiceover in the video editor; asked for only when Record is tapped.
            "android.permission.RECORD_AUDIO",
            "android.permission.PACKAGE_USAGE_STATS",
            "android.permission.REQUEST_DELETE_PACKAGES",
            "android.permission.REQUEST_INSTALL_PACKAGES",
        )
        Regex("<uses-permission[^>]*?android:name=\"([^\"]+)\"")
            .findAll(read("app/src/main/AndroidManifest.xml"))
            .map { it.groupValues[1] }
            .filterNot { it in allowed }
            .forEach { problems += "Unexpected permission: $it (add it to gradle/checks.gradle.kts on purpose)" }

        // 3. The core module stays free of Android, so its tests stay fast.
        sources("core/src").filter { Regex("(?m)^import androidx?\\.").containsMatchIn(it.readText()) }
            .forEach { problems += "Android import in core: ${name(it)}" }

        // 4. Design and hygiene rules.
        for (file in sources("app/src/main") + sources("core/src/main")) {
            val text = file.readText()
            if (file.name != "Motion.kt" && Regex("\\bspring\\(").containsMatchIn(text)) {
                problems += "Use one of the three springs in Motion.kt: ${name(file)}"
            }
            // The photo editor's stickers are emoji on purpose.
            if (file.name != "ImageEditor.kt" && text.codePoints().anyMatch { it in 0x1F000..0x1FAFF || it in 0x2600..0x27BF }) {
                problems += "Emoji or symbol icon in ${name(file)}"
            }
            if (Regex("\\b(TODO|FIXME)\\b").containsMatchIn(text)) {
                problems += "Unfinished marker in ${name(file)} (move it to ROADMAP.md)"
            }
        }

        // 5. Text must never fall back to black on the black theme (seen in 0.1.0).
        if (!read("app/src/main/kotlin/com/aveonix/app/ui/theme/Theme.kt").contains("contentColor =")) {
            problems += "Theme.kt must provide a content colour for the whole app"
        }

        // 6. No signing keys in the project.
        root.walkTopDown()
            .onEnter { it.name !in setOf(".git", "build", ".gradle") }
            .filter { it.extension in setOf("jks", "keystore", "p12") }
            .forEach { problems += "Signing key must not be committed: ${name(it)}" }

        if (problems.isNotEmpty()) {
            throw GradleException("Project checks failed:\n - " + problems.joinToString("\n - "))
        }
        println("Project checks passed (version $version).")
    }
}
