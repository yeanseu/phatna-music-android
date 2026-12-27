# Phatna Music (Android)

App ចាក់ចម្រៀង MP3 Offline + ស្វែងរក & ដោនឡូតពី YouTube ដោយផ្ទាល់លើ Android (Standalone `.apk` — មិនបាច់ Termux, មិនបាច់ Server)។

## មុខងារ
- **ចម្រៀង (Offline Library):** ចាក់ MP3 ពេលអត់ Internet, មាន Cover art, ស្វែងរកក្នុងបញ្ជី, លុបបទ
- **Background Playback (Media3 / ExoPlayer):** ចាក់ពេលបិទអេក្រង់, ប៊ូតុង Play/Pause/Next/Prev លើ Notification Bar & Lock Screen
- **ស្វែងរក & ដោនឡូត MP3:** ប្រើ `youtubedl-android` 0.18.1 (`yt-dlp` + `ffmpeg` + `quickjs`), Support Share link ពី YouTube ផ្ទាល់
- **Update `yt-dlp` ក្នុង App:** ចូលផ្ទាំង **កំណត់** → ចុច **Update (Stable)** ឬ **Nightly** ពេល YouTube ប្តូរប្រព័ន្ធ (មិនបាច់ rebuild `.apk`)

## របៀប Build `.apk` ដោយ GitHub Actions
1. Push កូដនេះឡើង GitHub repository របស់អ្នក
2. ចូលផ្ទាំង **Actions** → **Build Phatna Music APK** → រង់ចាំប្រហែល 3–5 នាទី
3. ចុចដោនឡូត **`PhatnaMusic-arm64-v8a.apk`** ពី Artifact ឬ Release

> សូមប្រើសម្រាប់តែខ្លឹមសារដែលអ្នកមានសិទ្ធិទាញយកទុកស្តាប់ផ្ទាល់ខ្លួនប៉ុណ្ណោះ។
