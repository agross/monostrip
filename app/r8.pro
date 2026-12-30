-dontobfuscate

# Shizuku instantiates this service by name outside the app process.
-keep class de.therightstuff.monostrip.TintService { public <init>(); }

# Shizuku references these compile-time annotations without bundling AndroidX.
-dontwarn androidx.annotation.NonNull
-dontwarn androidx.annotation.Nullable
-dontwarn androidx.annotation.RestrictTo
