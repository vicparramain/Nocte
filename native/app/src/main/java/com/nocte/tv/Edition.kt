package com.nocte.tv

/**
 * Which Nocte this is: one codebase, two editions (build.gradle.kts' flavors; docs/spike.md, the shared Nocte).
 * - NocteOS (com.nocte.os): the household's Streamer, its home and its whole TV.
 * - The shared Nocte (com.nocte.tv): everything of NocteOS on a friend's Android TV, as an app beside that TV's own
 *   launcher (Música, Directo, the services, the TV's apps), but what NocteOS has as the TV's home or by what a computer
 *   granted it over adb, and the household's own soundbar. Nothing is granted from a computer there, ever.
 *
 * A third edition (Jellyfin and Juegos alone, for a relative's TV) retired on 29 December 2026 (native/docs/roadmap.md,
 * step 2): both editions have everything it lacked.
 *
 * Each part one edition lacks asks its own switch here, so one part can come or go alone. They are constants: R8 leaves
 * out of an edition what they gate, and src/plus's AndroidManifest.xml takes out its components and permissions.
 */
object Edition {
    /** NocteOS, the household's. */
    const val OS = BuildConfig.OS

    /** The shared Nocte, for a friend's TV. */
    const val PLUS = BuildConfig.PLUS

    /**
     * The TV's home, and what NocteOS has only because Google TV's launcher is off: HomeAlias and the launcher's check
     * (apps/HomeCheck.kt); the remote's buttons (keys/KeyService.kt), with them Panel rápido by Home held, the
     * Temporizador's TV put to sleep and the phone's remote over another app; Cast's keeper and Nocte's own adb connection
     * (apps/: CastKeeper, CastBoot, SelfAdb, AdbTls, PairingReader), Ajustes de Android's Chromecast. NocteOS's alone.
     */
    const val HOME = OS

    /**
     * Writing the TV's own settings, which WRITE_SECURE_SETTINGS lets (granted by the computer over adb, tvspike.py): Ajustes
     * › Reposo (screen_off_timeout, sleep_timeout, the screensaver's settings: dream/Rest.kt) and Música holding the TV's
     * sleep off while it plays (music/MusicAwake.kt). NocteOS's alone: the shared Nocte keeps its own screen on for the music
     * instead (music/MusicRest.kt).
     */
    const val TV_SETTINGS = OS

    /**
     * The remote's Home opening Nocte by a service its person switches on in the TV's own Accesibilidad (keys/HomeButton.kt). The
     * shared Nocte's alone: NocteOS is the TV's home, and needs none.
     */
    const val HOME_BUTTON = PLUS

    /**
     * The keys and Trakt's sign-in sent from home to a friend's TV, in a file it alone opens beside Nocte's releases
     * (update/Delivery.kt, native/tools/deliver.py). The shared Nocte's alone: the household's come from its computer.
     */
    const val DELIVERIES = PLUS

    /** The household's Sonos soundbar (sonos/): Ajustes › Sonido, the player's and Panel rápido's switches. NocteOS's alone. */
    const val SOUNDBAR = OS
}
