# AAPT2 and AndroidX/Compose consumer rules keep manifest entry points automatically.
# Strip verbose/debug/info logging in release builds for privacy and smaller DEX.
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
