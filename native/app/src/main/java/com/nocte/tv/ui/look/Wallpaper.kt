package com.nocte.tv.ui.look

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * The canvas of the screens about no title (Ajustes and its pages, the first-run wizard, Buscar, Inicio with the apps
 * alone): Brisa's ground ([Ground]), as every screen's but the window's, the screensaver's and the player's. The name is
 * kept for its callers.
 */
@Composable
fun WallpaperGround(modifier: Modifier = Modifier) = BrisaGround(modifier)
