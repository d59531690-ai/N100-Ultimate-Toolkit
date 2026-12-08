# N100 Ultimate Toolkit

Android companion dashboard for the OnePlus Nord N100 (BE2013), intended to run on a separate Android controller such as a Lenovo tablet.

## Version 3.0
- Shows controller-device Android information.
- Scans USB devices visible to Android USB Host / OTG.
- Offers an optional Magisk root check on the controller.
- Copies ADB and Fastboot diagnostic commands to the clipboard for Termux.
- Links to the Ubuntu Touch device page and the supplied EU OxygenOS firmware source.
- Does **not** implement an ADB/Fastboot engine, bootloader unlock, firmware download/verification, partition backup, or flashing.

## Build
GitHub Actions builds a debug APK on pushes to `main` and on manual workflow dispatch. Download `app-debug.apk` from the workflow artifact.

## Safety
Unlocking the bootloader normally wipes user data. Do not flash images unless the exact device, firmware, partition, slot and checksum are verified.
