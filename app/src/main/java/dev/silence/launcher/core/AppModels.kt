package dev.silence.launcher.core

import android.graphics.drawable.Drawable
import android.os.UserHandle

enum class ProfileKind {
    PRIMARY,
    WORK,
    CLONED_OR_OTHER
}

data class LaunchableApp(
    val uidKey: String,
    val packageName: String,
    val className: String,
    val userHandle: UserHandle,
    val profileKind: ProfileKind,
    val profileBadge: String?,
    val label: String,
    val icon: Drawable?
)

data class PinnedAppItem(
    val uidKey: String,
    val packageName: String,
    val className: String? = null,
    val customLabel: String? = null,
    val glyph: String = "[>]"
)

val AvailableGlyphs = listOf(
    "[>]", "[#]", "[*]", "[+]", "[=]",
    "[!]", "[@]", "[~]", "[01]", "[TX]",
    "[WK]", "[HM]"
)
