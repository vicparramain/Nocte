package com.nocte.tv

import android.content.Context
import android.os.Build
import android.view.Display
import android.view.WindowManager

/**
 * What an older Android keeps in another place, where a part of Nocte's asks for it in more than one screen. The shared Nocte
 * runs from Android 9 on (build.gradle.kts's minSdk), NocteOS from Android 12: R8 folds these to the newer call there. What one
 * part alone asks for, it asks by itself; what an older Android cannot do is not shown there (docs/spike.md, the shared Nocte).
 */
object Older {
    /** The display a screen shows on. */
    fun display(context: Context): Display? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) context.display
        else @Suppress("DEPRECATION") context.getSystemService(WindowManager::class.java)?.defaultDisplay
}
