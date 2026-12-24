package com.example.service

/** How the owner proves who they are when they ask to unlock. */
enum class UnlockRoute {
    /** Android's own biometric prompt, with the phone's PIN, pattern or password as its fallback. */
    SYSTEM_PROMPT,

    /** The app's PIN pad, drawn inside the shield. */
    APP_PIN,

    /** Nothing is set up that could verify anyone. */
    NONE;

    companion object {
        fun decide(canUseBiometric: Boolean, isDeviceSecure: Boolean, hasAppPin: Boolean): UnlockRoute =
            when {
                canUseBiometric -> SYSTEM_PROMPT
                hasAppPin -> APP_PIN
                isDeviceSecure -> SYSTEM_PROMPT
                else -> NONE
            }
    }
}

/**
 * Remembers which app was on screen when the shield went up, and decides when it has to be brought
 * back because something (such as the home gesture on Android 13 and older) moved the phone away.
 */
class ReturnGuard(
    private val maxReturns: Int = 5,
    private val windowMs: Long = 30_000L
) {
    private val recentPackages = ArrayDeque<String>()
    private val returns = ArrayDeque<Long>()

    var protectedPackage: String? = null
        private set
    private var homePackage: String? = null

    /** Called for every window change while unlocked. */
    fun onWindowChanged(packageName: String) {
        recentPackages.remove(packageName)
        recentPackages.addFirst(packageName)
        while (recentPackages.size > MAX_RECENT) recentPackages.removeLast()
    }

    fun onLocked(homePackage: String?, isLaunchable: (String) -> Boolean) {
        this.homePackage = homePackage
        returns.clear()
        protectedPackage = recentPackages.firstOrNull { it == homePackage || isLaunchable(it) }
    }

    fun isHome(packageName: String): Boolean = homePackage != null && packageName == homePackage

    /** The limit stops an endless tug of war with an app that keeps closing itself. */
    fun shouldReturn(nowMs: Long): Boolean {
        val target = protectedPackage ?: return false
        if (target == homePackage) return false
        while (returns.isNotEmpty() && nowMs - returns.first() > windowMs) returns.removeFirst()
        if (returns.size >= maxReturns) return false
        returns.addLast(nowMs)
        return true
    }

    private companion object {
        const val MAX_RECENT = 8
    }
}
