# Preserve line numbers for Google Play Console deobfuscated stack traces
# while stripping original source file paths.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Native JNI entry point for libpty.so
-keep class com.devwithzachary.completelinuxinstaller.engine.PtyNative { *; }

# Enums persisted by .name and restored via valueOf() in SharedPreferences / containers.json
-keepclassmembers enum com.devwithzachary.completelinuxinstaller.model.PackageManagerType { *; }
-keepclassmembers enum com.devwithzachary.completelinuxinstaller.engine.desktop.DesktopEnvironment { *; }
-keepclassmembers enum com.devwithzachary.completelinuxinstaller.engine.desktop.DesktopLayoutPreset { *; }
-keepclassmembers enum com.devwithzachary.completelinuxinstaller.engine.desktop.DesktopTouchMode { *; }
-keepclassmembers enum com.devwithzachary.completelinuxinstaller.engine.desktop.DesktopBackend { *; }
