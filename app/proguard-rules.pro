# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

-optimizations
# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

-keep class * extends com.google.protobuf.GeneratedMessageLite { *; }

# Gson constructs both types reflectively and uses their field names as JSON keys.
-keep class app.morphe.extension.shared.spoof.js.nsigsolver.runtime.SolverOutput {
    <init>();
    <fields>;
}
-keep class app.morphe.extension.shared.spoof.js.nsigsolver.runtime.ResponseData {
    <init>();
    <fields>;
}

-keepnames class * extends io.github.nexalloy.morphe.Fingerprint
-keepclassmembers class **.* {
    public <init>(android.content.Context, android.util.AttributeSet);
}
-keep public class * extends android.graphics.drawable.Drawable { public <init>(...); }

# Return YouTube Dislike reads this method once during class initialization.
-keepclassmembers class app.morphe.extension.youtube.patches.ForceRenderNextPatch {
    public static boolean isPatchIncluded();
}

# Xposed sets this before ShortsFilter caches whether to hide action button labels.
-keepclassmembers class app.morphe.extension.youtube.patches.components.ShortsFilter {
    public static boolean isPatchIncluded();
}

# Uncomment this to preserve the line number information for
# debugging stack traces.
#-keepattributes SourceFile,LineNumberTable

# If you keep the line number information, uncomment this to
# hide the original source file name.
#-renamesourcefileattribute SourceFile

-assumenosideeffects class app.morphe.extension.shared.settings.* {
    public <init>(...);
}

#
-dontwarn io.github.libxposed.annotation.**
-adaptresourcefilecontents META-INF/xposed/java_init.list
-keep,allowoptimization,allowobfuscation public class * extends io.github.libxposed.api.XposedModule {
    public <init>();
}

# Shared types referenced from the separately dexed Piko extension.
-keep class app.morphe.extension.shared.Utils { public *; }
-keep class app.morphe.extension.shared.Logger { public *; }
-keep class app.morphe.extension.shared.Logger$LogMessage { *; }
-keep class app.morphe.extension.shared.ResourceType { *; }
-keep class app.morphe.extension.shared.ResourceUtils { public *; }
-keep class app.morphe.extension.shared.StringRef { public *; }
-keep class app.morphe.extension.shared.settings.Setting { public *; protected *; }
-keep class app.morphe.extension.shared.settings.Setting$ImportExportCallback { *; }
-keep class app.morphe.extension.shared.settings.BooleanSetting { public *; }
-keep class app.morphe.extension.shared.settings.StringSetting { public *; }
-keep class app.morphe.extension.shared.settings.preference.SharedPrefCategory { public *; protected *; }
-keep interface kotlin.jvm.functions.Function0 { *; }
-keep interface kotlin.jvm.functions.Function1 { *; }

# These Morphe injection points are replaced by runtime hooks.
-keepclassmembers class app.morphe.extension.youtube.patches.captions.CaptionOriginalLanguage {
    public static boolean isPatchIncluded();
}
-keepclassmembers class app.morphe.extension.youtube.patches.captions.AutoCaptionsPatch {
    private static *** captionScope(app.morphe.extension.youtube.patches.VideoInformation$PlaybackController);
}
-keepclassmembers class app.morphe.extension.youtube.patches.captions.AutoTranslateCaptionsPatch {
    private static boolean isPatchIncluded();
}
