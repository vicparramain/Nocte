# NocteOS's own rules, beside proguard-rules.pro (build.gradle.kts: the os flavor's)

# libadb-android (apps/AdbTls.kt), Nocte's adb by wireless debugging: its TLS context emptied by reflection after a key is
# forgotten (AdbTls.forget), and its pairing's SPAKE2. Both small: kept whole, so nothing reflective breaks on the TV.
# Conscrypt keeps its own classes (its AAR's rules); libadb-android finds it by name (org.conscrypt.OpenSSLProvider).
-keep class io.github.muntashirakon.adb.** { *; }
-keep class io.github.muntashirakon.crypto.** { *; }
