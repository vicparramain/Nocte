package com.nocte.tv

/**
 * The spike's switches: parts of a screen left out, from the intent's "off" extra (comma-separated),
 * so the bench can tell what a frame costs. Inicio reads "hero", "heroinfo", "atmosphere",
 * "pictures" and the like. Set before the screen is composed (MainActivity.take) and read while it composes.
 * Also the desktop's "landscape" (what moves in it stands still), "warm" (Noche cálida's veil), Ajustes' "sheetglass" (the
 * sheet's surface), "railfade" (its sections' fading ends and their layer) and "pane" (the pane's rows). The dev provider's
 * "tuning" sets them while Nocte runs: a screen takes them as it is next composed (Ajustes each time it opens), with no
 * restart of the one on show.
 */
object Tuning {
    @Volatile
    var off: Set<String> = emptySet()
        private set

    fun take(extra: String?) {
        off = extra?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }?.toSet() ?: emptySet()
    }

    fun on(part: String): Boolean = part !in off
}
