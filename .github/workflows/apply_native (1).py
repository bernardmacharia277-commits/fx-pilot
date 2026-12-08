import shutil, re, os
pkg = "android/app/src/main/java/com/fxpilot/app/"
os.makedirs(pkg, exist_ok=True)
for f in ("MainActivity.java", "ScreenCapturePlugin.java", "ScreenCaptureService.java"):
    shutil.copy(f, pkg + f)
mp = "android/app/src/main/AndroidManifest.xml"
s = open(mp, encoding="utf-8").read()
perms = ''.join('    <uses-permission android:name="android.permission.%s" />\n' % p for p in
    ("CAMERA", "FOREGROUND_SERVICE", "FOREGROUND_SERVICE_MEDIA_PROJECTION", "POST_NOTIFICATIONS"))
if "FOREGROUND_SERVICE_MEDIA_PROJECTION" not in s:
    s = s.replace("</manifest>", perms + "</manifest>")
    s = s.replace("</application>", '        <service android:name=".ScreenCaptureService" android:foregroundServiceType="mediaProjection" android:exported="false" />\n    </application>')
open(mp, "w", encoding="utf-8").write(s)
print("native files applied")
