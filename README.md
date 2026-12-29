# Drive Prep DMV Quest

Native Kotlin / Jetpack Compose Android app with advanced multiple-choice
practice based on the California Driver's Handbook DL 600 (Rev. 6/2025).

Modes: Daily Challenge, Exam Simulator (36 questions, pass at 30),
Adaptive Practice, Sign Lab, Mistake Garage, Numbers Drill,
Scenario Challenge, category mastery, XP, streaks and achievements.

## Clone and run

### PC terminal
```bash
git clone https://github.com/hamidmusavi988-coder/driveprep-dmv-quest.git
cd driveprep-dmv-quest
gradle assembleRelease
```

### Termux
```bash
pkg install git
git clone https://github.com/hamidmusavi988-coder/driveprep-dmv-quest.git
```
Building the APK needs the Android SDK / Gradle on a PC, or GitHub Actions:
every push to `main` builds the APK and publishes it as a Release asset.
The release APK is signed locally with the permanent Drive Prep key so
updates install over the old app and keep progress.

Not affiliated with the California DMV.
