# Privacy and diagnostics

The app receives preview images and camera data locally over USB. Builds from this source do not request Internet or phone-camera permissions. The project contains no built-in analytics, accounts or cloud upload.

JPEG previews, downloaded camera originals, phone MP4 proxies and exported diagnostic ZIP files are saved only when the corresponding action is requested. The app also maintains a local diagnostic log. Exported files can contain your scene, camera settings and file names. Camera originals may carry EXIF and other metadata from the camera.

The app's Android backup rules include only shared preferences. Private captures and logs are excluded from app cloud backups and Android device transfers. Files exported to shared storage follow the backup settings for that storage. The published 0.5.3 APK requests phone-camera permission and uses Android's default app backup rules.

Before posting an Issue or diagnostic archive, remove personal images, camera serial numbers, private network addresses, local user paths and any credentials. The original development logs and personal test media are not part of this repository.
