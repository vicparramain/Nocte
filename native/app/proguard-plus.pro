# The shared Nocte's own rules, beside proguard-rules.pro (build.gradle.kts: the plus flavor's)

# Compose does a screen reader's work only while something reads the screen (system/ScreenReaders.kt): the Home button's service
# (keys/HomeButton.kt) hears the remote's keys and nothing else, and with it on Compose would write the whole screen out at every change.
-assumevalues class androidx.compose.ui.platform.AndroidComposeViewAccessibilityDelegateCompat {
    boolean isEnabled$androidx_compose_ui_ui() return com.nocte.tv.system.ScreenReaders.on;
}
