# Release is signed with the debug keystore so it sideloads, but it is not debuggable.

-keep class com.liquidglass.tvlauncher.MainActivity { *; }

-keep class androidx.tvprovider.media.tv.** { *; }
-dontwarn androidx.tvprovider.**
-dontwarn kotlinx.coroutines.**
