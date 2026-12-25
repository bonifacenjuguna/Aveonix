package com.aveonix.app

import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon

/** The quick options shown when the app icon is held on the home screen. */
object Shortcuts {
    private const val PREFIX = "com.aveonix.app.SHORTCUT."

    private enum class Item(val id: String, val label: Int, val icon: Int) {
        SEARCH("search", R.string.find, R.drawable.ic_shortcut_search),
        FAVORITES("favorites", R.string.drawer_favorites, R.drawable.ic_shortcut_star),
        DOWNLOADS("downloads", R.string.place_downloads, R.drawable.ic_shortcut_download),
        TRASH("trash", R.string.shortcut_trash, R.drawable.ic_shortcut_trash),
    }

    // Set from code so the debug build, with its different package name, works too.
    fun publish(context: Context) {
        val manager = context.getSystemService(ShortcutManager::class.java) ?: return
        runCatching {
            manager.dynamicShortcuts = Item.entries.take(manager.maxShortcutCountPerActivity).mapIndexed { rank, item ->
                ShortcutInfo.Builder(context, item.id)
                    .setShortLabel(context.getString(item.label))
                    .setIcon(Icon.createWithResource(context, item.icon))
                    .setRank(rank)
                    .setIntent(Intent(context, MainActivity::class.java).setAction(PREFIX + item.id))
                    .build()
            }
        }
    }

    fun from(intent: Intent?): String? = intent?.action?.takeIf { it.startsWith(PREFIX) }?.removePrefix(PREFIX)
}
