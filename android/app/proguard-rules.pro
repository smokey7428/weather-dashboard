# The native app does not minify: R8 cannot be runtime-verified in this
# environment, and the dex is a small part of the APK (the bundled GeoNames
# list dominates it). These rules are here so enabling minification later cannot
# silently strip a class the app needs.

# Keep the Compose runtime's reflection-heavy entry points.
-keepclassmembers class androidx.compose.runtime.** { *; }
-dontwarn androidx.compose.**
