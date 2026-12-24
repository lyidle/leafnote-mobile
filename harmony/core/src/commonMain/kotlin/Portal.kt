package org.leafnote.mobile.bridge

import org.leafnote.mobile.core.*

/** Called synchronously from the single ArkUI engine. User data never selects a symbol. */
class Portal {
    private val plugins = PluginCenter()
    private val product = Product()

    fun request(op: String, a: String, b: String, number: Long): String =
        when (op) {
            "load" -> plugins.refresh(a, number == 1L).flag()
            "restore" -> plugins.restore(a).flag()
            "snapshot" -> plugins.snapshot()
            "list" ->
                plugins.browse(number == 1L, a).joinToString("\n") { p ->
                    val status = plugins.status(p)
                    listOf(
                            p.id,
                            p.version,
                            p.author,
                            p.name,
                            p.summary,
                            p.kind,
                            p.content,
                            p.local.flag(),
                            status.installed.flag(),
                            status.enabled.flag(),
                            status.update.flag(),
                            status.conflict.flag(),
                        )
                        .joinToString("\t")
                }
            "subscribe" -> plugins.subscribe(a).flag()
            "toggle" -> plugins.toggle(a).flag()
            "remove" -> plugins.remove(a).flag()
            "apply" -> plugins.active(a)?.let { product.apply(it, b) }.orEmpty()
            else -> product.request(op, a, b, number)
        }
}

internal fun Boolean.flag() = if (this) "1" else "0"

internal fun String.cell() =
    replace("%", "%25").replace("\r", "%0D").replace("\n", "%0A").replace("\t", "%09")
