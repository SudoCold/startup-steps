# Startup Steps

Startup Steps is an offline Android app for learning how startups work. It contains 116 lessons across 12 stages, from the first customer problem through funding, ownership, and growth. Each lesson includes a plain-language definition, two examples, and explanations of how the concept works, why it matters, and what it is easy to confuse with.

- **Learn** opens your current lesson and recommends the first unread lesson.
- **Roadmap** groups lessons into stages and links directly to earlier concepts you may want to read.
- **Glossary** searches lesson titles, acronyms, and alternate names.
- **Saved** holds your bookmarks. Reading positions and progress stay on your device.

Lessons, search, and progress work without a connection. The optional reference links open in your browser.

Android screenshots: [Learn](docs/screenshots/learn.png) and [Roadmap](docs/screenshots/roadmap.png).

## Install

Download the APK in [Releases](../../releases/latest) and open it on Android 8.0 or newer. If prompted, allow APK installs for the app you used to open it. The release also includes a SHA-256 checksum.

## Build and check

Install PowerShell 7, JDK 21, Android SDK Platform 35, and Android Build Tools 35.0.0. Set `JAVA_HOME` and `ANDROID_HOME`, or pass the paths directly. The app uses Java and Android's built-in views and preferences. Gradle and third-party runtime packages are unnecessary.

```powershell
./scripts/check.ps1
./scripts/build.ps1
```

The development APK and checksum are in `dist/`. To enable automated builds, copy `scripts/android-workflow.yml` to `.github/workflows/android.yml` and push with a GitHub credential that can update workflows. To create your own release signing key for a new distribution, use `./scripts/new-release-key.ps1`. For an update to this app, restore the original release key and password file in the local `.signing/` directory, then run `./scripts/build.ps1 -Release`. Back up those files together in secure storage. They must stay outside version control. An install signed with a development key cannot update an install signed with the release key.

## Add or edit a lesson

`app/src/main/assets/curriculum.txt` holds the stages and lessons in reading order. A stage begins with `# ` followed by title, summary, and an HTTPS reference, separated by pipes. Each lesson is one line with nine pipe-separated fields:

```text
id|Title|aliases|prerequisite-id,another-id|definition|everyday example|explanation|why it matters|easy to mix up
```

Add a matching `id|example` line to `detail.txt`. Separate paragraphs in the second example with ` ~ `. Keep lesson IDs stable so saved progress still matches after edits. Use a preceding lesson for each prerequisite. Run the check script before submitting a change.
