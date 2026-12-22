# adsr-android
Anti-Detection screen recorder for Android devices, no root needed.

## How does it work?
ADSR uses Shizuku to invoke Android's native 'screenrecord' binary under '/system/bin/screenrecord' to record the screen instead of 'MediaProjection' which modern apps detect.

## Requirements
- A 64-bit Android device running Android 11 or newer.
- Battery Useage for both Shizuku and ADSR set to Unrestricted to prevent recording cutoffs.

## Known limitations
Due to the limitations of Android's 'screenrecord' binary, ADSR has the following limitations:
- Video only [no audio yet.]
- 180 second limit per video.

## License
Licensed under the **GPLv3 License**.