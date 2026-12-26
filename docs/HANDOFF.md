# Hand-off rules

One roadmap version at a time. Each must work on its own.

Every delivery includes:

1. Full project zip (and a patch zip from 0.2 on).
2. Commit subject, commit description and tag, each in its own separate text block, plain text only, never as git or PowerShell commands.
3. ROADMAP.md ticked, CHANGELOG.md updated, version raised in `app/build.gradle.kts` (`versionName` and `versionCode`).
4. docs/NEW_CHAT_PROMPT.txt rewritten for the next step.
5. An honest note of what was tested and what was not.

## Design rules (always)

- No cards (Home's existing cards are the only exception), no gradients, no emoji as icons.
- Change only the pages that were asked for.
- The full list is in docs/PRODUCT.md, "Design rules".
