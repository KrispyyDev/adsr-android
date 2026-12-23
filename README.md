# adsr-android
Anti-Detection screen recorder for Android devices, no root needed.

## How does it work?
ADSR uses Shizuku to invoke Android's native `screenrecord` binary under `/system/bin/screenrecord` to record the screen instead of `MediaProjection` which modern apps detect.

## Requirements
- A 64-bit Android device running Android 11 or newer.
- [Shizuku](https://shizuku.rikka.app/)
- Battery Usage for both Shizuku and ADSR set to Unrestricted to prevent recording cutoffs.

## Known limitations
Due to the limitations of Android's `screenrecord` binary, ADSR has the following limitations:
- Video only [no audio yet.]
- Videos over 180 seconds are split into parts.

## Notes
- Without root, Shizuku must be restarted after a reboot.
- The developer of this app is not responsible for any misuse done using this app.

## License
Licensed under the **GPLv3 License**.