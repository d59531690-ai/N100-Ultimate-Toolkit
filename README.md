# N100 Ultimate Toolkit

Android controller app for OnePlus Nord N100 BE2013 / bengal, intended for a rooted Lenovo TB-8505F controller.

## Version 5.0 development

- Preserves the existing controller model, Android version and fingerprint detection.
- Root shell terminal for ADB and Fastboot using the installed Termux / Magisk binary path.
- ADB and Fastboot diagnostic command presets and copy controls.
- TWRP image picker, SHA-256 verification against the previously supplied N100 Android 11 image, and temporary fastboot boot only.
- Partition backup helpers for one, selected, or firmware-set partitions (userdata excluded).
- Individual and selected-partition restore helpers with confirmation dialogs.
- GPT partition manifest command; does not fabricate unavailable start sectors or generate a MediaTek scatter file for Qualcomm hardware.
- Magisk / active-slot checks and launch shortcut.
- Diagnostic log export to a TXT file.

## Important operation requirements

Close Termux before using the app terminal so there is only one ADB server accessing USB. The controller must have root permission. Raw partition backup and restore require the N100 to be booted into TWRP (or another root ADB environment) and adb shell id must report uid=0.

The supplied TWRP image is a boot image for OnePlus Nord N100 / billie2 / Android 11. Version 5.0 verifies its SHA-256 and uses fastboot boot only; it does not flash a guessed recovery partition.

The N100 is Qualcomm/Bengal, not MediaTek. A conventional MediaTek scatter file is not appropriate. GPT start sectors are included only when exposed by the running recovery environment; unavailable values are explicitly marked.

Full firmware-set backup excludes userdata. A full automatic restore remains disabled until a complete GPT map and backup manifest are validated. Verify all images, slots and checksums before any restore. Incorrect raw writes can brick the phone.

## Build

GitHub Actions builds a debug APK on pushes to main and v5.0-development, and on manual workflow dispatch. Download app-debug.apk from the artifact named N100-Ultimate-Toolkit-v5-APK.
