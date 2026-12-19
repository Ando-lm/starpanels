# Keep kotlinx.serialization metadata for release builds when minification is enabled later.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class gg.starpanels.app.data.** { *; }
