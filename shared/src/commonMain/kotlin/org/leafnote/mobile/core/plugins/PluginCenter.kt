package org.leafnote.mobile.core

private class Subscription(val plugin: Plugin, val enabled: Boolean)

class PluginStatus
internal constructor(
    val installed: Boolean,
    val enabled: Boolean,
    val update: Boolean,
    val conflict: Boolean,
)

/** A catalog is replaceable. Installed items come from an independently validated snapshot. */
class PluginCenter {
    private var feed: Map<String, Plugin> = emptyMap()
    private var subscriptions = linkedMapOf<String, Subscription>()

    fun refresh(text: String, local: Boolean): Boolean = runCatching {
        feed = parseCatalog(text, local)
    }
        .isSuccess

    fun restore(text: String): Boolean = runCatching {
        require(text.length <= 640 * 1024)
        val next = linkedMapOf<String, Subscription>()
        if (text.isNotEmpty())
            text.lineSequence().forEach { row ->
                val flags = row.split('\t', limit = 3)
                require(
                    flags.size == 3 && flags[0] in setOf("0", "1") && flags[1] in setOf("0", "1")
                )
                val plugin = readRow(flags[2], flags[0] == "1")
                require(
                    next.size < 64 &&
                        next.put(plugin.id, Subscription(plugin, flags[1] == "1")) == null
                )
            }
        subscriptions = next
    }
        .isSuccess

    fun snapshot(): String =
        subscriptions.values.joinToString("\n") {
            (if (it.plugin.local) "1" else "0") +
                "\t" +
                (if (it.enabled) "1" else "0") +
                "\t" +
                it.plugin.row()
        }

    fun browse(installed: Boolean, query: String): List<Plugin> {
        // A full ID from discovery must not match a different subscription after removal.
        if (installed && (query in feed || query in subscriptions)) {
            return listOfNotNull(subscriptions[query]?.plugin)
        }
        val source = if (installed) subscriptions.values.map { it.plugin } else feed.values
        return source.filter { it.matches(query) }
    }

    fun installed(id: String) = id in subscriptions

    /** Compare the displayed row, so a conflicting feed never blocks the installed copy. */
    fun status(plugin: Plugin): PluginStatus {
        val old = subscriptions[plugin.id]
        val conflict = old != null && !plugin.sameSource(old.plugin)
        return PluginStatus(
            installed = old != null && !conflict,
            enabled = old?.enabled == true && !conflict,
            update = !conflict && hasUpdate(plugin.id),
            conflict = conflict,
        )
    }

    fun enabled(id: String) = subscriptions[id]?.enabled == true

    fun active(id: String): Plugin? = subscriptions[id]?.takeIf { it.enabled }?.plugin

    fun hasUpdate(id: String): Boolean {
        val old = subscriptions[id] ?: return false
        return feed[id]?.newerThan(old.plugin) == true
    }

    fun subscribe(id: String): Boolean {
        val plugin = feed[id] ?: return false
        val old = subscriptions[id]
        if (old == null && subscriptions.size >= 64 || old != null && !plugin.newerThan(old.plugin))
            return false
        subscriptions[id] = Subscription(plugin, old?.enabled ?: false)
        return true
    }

    fun toggle(id: String): Boolean {
        val old = subscriptions[id] ?: return false
        subscriptions[id] = Subscription(old.plugin, !old.enabled)
        return true
    }

    fun remove(id: String) = subscriptions.remove(id) != null
}
