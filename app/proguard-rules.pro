# MyStock keeps R8 disabled in release for maximum field-debuggability.
# These rules apply if minification is enabled in a future version.
-keep class com.mystock.app.core.NativeCore { *; }
-keep class kotlinx.serialization.json.** { *; }
-dontwarn com.google.mlkit.**
