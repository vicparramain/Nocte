# NocteOS's own rules, beside proguard-rules.pro (build.gradle.kts: the os flavor's)

# libadb-android (apps/AdbTls.kt), Nocte's adb by wireless debugging: its TLS context emptied by reflection after a key is
# forgotten (AdbTls.forget), and its pairing's SPAKE2. Both small: kept whole, so nothing reflective breaks on the TV.
# Conscrypt keeps its own classes (its AAR's rules); libadb-android finds it by name (org.conscrypt.OpenSSLProvider).
-keep class io.github.muntashirakon.adb.** { *; }
-keep class io.github.muntashirakon.crypto.** { *; }

# No screen reader's work in the household's edition. KeyService, which only reads the remote's three app buttons, is an
# accessibility service, so Compose built the whole screen's semantics again at every change, for nobody: 1.3 s of the
# interface's thread in the 3.9 s of a walk down Inicio (30 December 2026). TalkBack would find nothing to read here; the
# shared Nocte, which has no KeyService, keeps all of it.
-assumevalues class androidx.compose.ui.platform.AndroidComposeViewAccessibilityDelegateCompat {
    boolean isEnabled$androidx_compose_ui_ui() return false;
}
