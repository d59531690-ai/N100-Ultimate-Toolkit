# N100 Ultimate Toolkit

Starter Android app project for the OnePlus Nord N100 (B2013).

## Included in this starter
- Android app displaying device/build information.
- GitHub Actions workflow to build a debug APK automatically.
- A foundation for adding ADB/Fastboot guidance, firmware checks and Ubuntu Touch preparation.

## Important
This starter does **not** flash firmware, unlock the bootloader, install recovery, or root the phone. Those features need device-specific validation and explicit safety checks. Do not flash firmware unless the exact model/region and package have been verified.

## Build
Push this project to GitHub. The workflow at `.github/workflows/android.yml` builds the debug APK on every push to `main`. Download it from the Actions run's Artifacts section.
