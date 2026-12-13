Hacking Toolkit (prank) - build steps
1. Put rick.mp4 in app/src/main/assets/  (next to index.html)
   Tip: ffmpeg -i in.mp4 -vf scale=-2:720 -crf 28 -movflags +faststart rick.mp4
2. Put your cat .gif files in app/src/main/assets/gifs/
3. Open this folder in Android Studio, let Gradle sync
4. Build > Build Bundle(s) / APK(s) > Build APK(s)  -> app/build/outputs/apk/debug/app-debug.apk
