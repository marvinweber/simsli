---
name: simsli-release
description: >-
  Use this skill when preparing, bumping, building, verifying, or publishing a new release of Simsli (Android app, Wear OS companion, and server).
---

# Simsli Release Runbook

This skill guides the deterministic release workflow for Simsli across all modules:
- Android Phone App (Google Play Bundle & FOSS APK)
- Wear OS Companion App (Google Play Bundle)
- Simsli Go Server & Docker Image

---

## Prerequisites & Architecture

- **Java Environment**: `JAVA_HOME` must be explicitly defined in your shell environment before executing scripts or Gradle commands (e.g., `export JAVA_HOME="/path/to/jdk"`).
- **Version Authority**: `version.properties` at repository root controls versioning across `:app` and `:wear`.
- **Server Version Sync**: Root Gradle tasks (`bumpPatch`, `bumpMinor`, `bumpMajor`) update `version.properties`, `server/Dockerfile` (`ARG VERSION=...`), and `server/internal/config/config.go` (`var Version = "..."`).
- **Signing**: Keystore settings live in `local.properties` (or env vars `RELEASE_KEYSTORE_*`). Git tags and commits **must** be signed (never use `--no-gpg-sign`).
- **Google Play Dual Bundles**: Phone and Wear OS require separate `.aab` artifacts under the same `applicationId` (`net.marvinweber.simsli`). Google Play requires unique version codes for each artifact: Phone uses `10_000_000 + versionCode` and Wear OS uses `20_000_000 + versionCode` to prevent collisions.
- **Client & Server Minimum Version Compatibility**:
  - **Server-side**: `server/internal/config/config.go` maintains `MinAppVersion: getEnv("SIMSLI_MIN_APP_VERSION", "x.y.z")` (broadcast via `/api/version`).
  - **App-side**: `app/.../AuthTokenStorage.kt` maintains `MIN_SERVER_API_VERSION = 1`, and `SettingsViewModel` checks for version mismatches (`isOutdatedServer` / `isOutdatedApp`).
  - When changes introduce breaking API/protocol changes or schema migrations, both the minimum required app version on the server (`MinAppVersion`) and the minimum required server version/API on the app must be reviewed and maintained in the same release commit.
- **Docker CI**: Pushing a tag (`v*`) triggers `.github/workflows/docker-publish.yml` to build and publish the multi-arch server image to GHCR.

---

## Workflow Steps

### Step 1: Pre-flight Verification

Run the verification helper:
```bash
./.agents/skills/simsli-release/scripts/verify-prerequisites.sh
```
Check the output for:
- ✅ Java runtime configured (`JAVA_HOME`)
- ⚠️ Release keystore configured in `local.properties` or environment:
  - If keystore credentials are configured, automated CLI builds can sign artifacts directly.
  - If **no keystore is configured**, do **not** ask about signing now — just note it and continue with the workflow. The user builds/signs the artifacts themselves; hand over to them only when Step 4 (build) is reached.
- ✅ Server `MinAppVersion` requirement displayed
- ✅ App `MIN_SERVER_API_VERSION` requirement displayed
- Review any pending uncommitted changes in git.

---

### Step 2: Change Analysis & User-Facing Changelog

1. Inspect commits since the last release tag:
   ```bash
   ./.agents/skills/simsli-release/scripts/get-commits-since-release.sh
   ```
2. **Propose Semver Version Bump**:
   - **`major`** (e.g. `0.3.3` -> `1.0.0`): Breaking database or protocol changes, fundamental architecture rewrites.
   - **`minor`** (e.g. `0.3.3` -> `0.4.0`): Major new features or capabilities (e.g. Wear OS companion app, new tabs/screens).
   - **`patch`** (e.g. `0.3.3` -> `0.3.4`): Bug fixes, UI polish, performance improvements.
3. **Client/Server Compatibility Check**:
   - Inspect changes since the last release for breaking API changes, schema migrations, or new protocol requirements.
   - Determine if `server/internal/config/config.go` (`MinAppVersion`) needs to be bumped.
   - Determine if the Android app introduces requirements for a newer minimum server version.
   - Include any required minimum version adjustments in the proposal for user confirmation.
4. **Draft a User-Facing Changelog**:
   - Write from the **user's perspective** (not git commit jargon or internal code refactors).
   - Group into clear sections:
     - 🚀 **What's New**: Exciting new capabilities and features.
     - ✨ **Improvements**: Polish, usability tweaks, UI enhancements.
     - 🐛 **Bug Fixes**: Stability, resolved crashes, sync fixes.
5. **Draft Compact Play Store Update Notes**:
   - Write very short and compact bullet points (< 500 chars).
   - Separate into distinct sections: **Phone App** and **Wear OS Companion App**.
6. **Mandatory Confirmation**:
   - **Ask the user to review and confirm** the proposed bump (`patch`, `minor`, `major`), any `MinAppVersion` changes, and the draft changelog text before executing any changes.

---

### Step 3: Bump Version & Update Changelog

1. Execute the confirmed bump type:
   ```bash
   ./.agents/skills/simsli-release/scripts/bump-version.sh <patch|minor|major>
   ```
   This invokes Gradle to atomically update:
   - `version.properties` (`versionCode` + 1, `versionMajor.Minor.Patch`)
   - `server/Dockerfile`
   - `server/internal/config/config.go`

2. If minimum version adjustments were approved, verify/update `MinAppVersion` in `server/internal/config/config.go` in the same commit.

3. Update `CHANGELOG.md`:
   - Prepend the approved user release notes under `## [X.Y.Z] - YYYY-MM-DD`.

4. Update `docs/FEATURE-SPEC.md` if any completed features now ship with this release.

---

### Step 4: Build & Verify Release Artifacts

> [!NOTE]
> If no release keystore is configured in `local.properties`, **stop here and hand over to the user** — they build and sign the release artifacts (Play Bundles and FOSS APK) themselves via Android Studio (`Build -> Generate Signed App Bundle / APK`). Do not ask which option they prefer (that was decided once — user builds when no keystore is configured); just tell them it's build time and pause until they confirm the artifacts are ready. Only if the user explicitly asks for it, run the CLI build helper (which produces unsigned artifacts):

Run the build helper:
```bash
./.agents/skills/simsli-release/scripts/build-release-artifacts.sh
```
This script:
1. Runs server unit tests (`go test ./...` in `server/`)
2. Runs Android unit tests (`testDebugUnitTest`)
3. Builds all three distribution artifacts:
   - Phone Play Bundle: `app/build/outputs/bundle/playRelease/app-play-release.aab`
   - Wear OS Play Bundle: `wear/build/outputs/bundle/release/wear-release.aab`
   - FOSS APK: `app/build/outputs/apk/foss/release/app-foss-release.apk`
4. Verifies their existence and prints file sizes and SHA256 checksums.

---

### Step 5: Git Commit & Signed Tag

1. Review changes:
   ```bash
   git diff version.properties server/ CHANGELOG.md docs/
   ```
2. Commit with signed git settings:
   ```bash
   git add version.properties server/Dockerfile server/internal/config/config.go CHANGELOG.md docs/FEATURE-SPEC.md
   git commit -m "chore(release): bump version to X.Y.Z (versionCode N)"
   ```
   *(If commit fails because the SSH agent is locked, stop immediately and ask the user to unlock it.)*
3. Create an annotated SSH-signed tag:
   ```bash
   git tag -s vX.Y.Z -m "Release vX.Y.Z: <Release Title / Summary>"
   ```

---

### Step 6: Publishing & Distribution
 
 > [!IMPORTANT]
 > **Do NOT push to remote automatically.** Never run `git push` on your own. Confirm with the user or provide the push commands for them to execute when ready.

 1. **Push to Remote (User Confirmation Required)**:
    ```bash
    git push origin main
    git push origin vX.Y.Z
    ```
    *(Pushing the tag triggers the Docker image build & publish workflow on GitHub Actions.)*

2. **Google Play Console (Compact Update Notes)**:
   - Open Play Console → Simsli.
   - **Phone track**: Create new release, upload `app-play-release.aab`.
   - **Wear OS track**: Upload `wear-release.aab` under the Wear OS release track.
   - **Always generate compact update notes at the end of the release run, in every language the app supports**:
     - Derive the language set from `app/src/main/res/xml/locales_config.xml` (currently English + German → Play Store locales `en-US` and `de-DE`).
     - Write **native, idiomatic text per language** — never a machine-translation-style echo of the English notes; keep tone and emoji consistent across languages.
     - Separate into **Phone App** and **Wear OS Companion App** sections.
     - Keep very short and compact (< 500 characters each) formatted as bullet points so they fit Play Store limits and can be pasted directly.
     - Phone and Wear OS are separate releases in the Play Console, so the notes are **separate per track**: group the `<locale>` blocks under a `## Phone` and a `## Wear OS` heading, e.g.:
       ```
       ## Phone

       <en-US>
       - ...
       </en-US>

       <de-DE>
       - ...
       </de-DE>

       ## Wear OS

       <en-US>
       - ...
       </en-US>

       <de-DE>
       - ...
       </de-DE>
       ```
       Inside a locale block, notes apply to that track only — no "Phone App:" / "Wear OS Companion App:" prefixes.
       Path convention: `/tmp/simsli-release-notes-vX.Y.Z.txt`. Print the path and `cat` the file so the content is easy to copy/paste into the Play Console; also print it inline in the final summary.

3. **GitHub Releases**:
   - Automated via script:
     ```bash
     ./.agents/skills/simsli-release/scripts/create-github-release.sh [--draft]
     ```
   - **Title Convention**: `Simsli x.y.z` (without leading "v", e.g. `Simsli 0.4.0`).
   - **Description**: Begin with an engaging summarizing sentence or paragraph featuring emojis celebrating the release highlights, followed by the categorized user changelog.
   - **Asset**: Attach FOSS APK named with convention `simsli-foss-x.y.z-<commithash>.apk` (e.g. `simsli-foss-0.4.0-fbfdcf2.apk`).
   - If `gh` is installed and authenticated, confirm with the user before publishing. If not installed, provide the direct GitHub URL and draft release notes.
