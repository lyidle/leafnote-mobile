package org.leafnote.mobile.core

private const val HEADER = "id\tversion\tauthor\tname\tdescription\tkind\tcontent"
const val CATALOG_LIMIT = 128 * 1024
const val CATALOG_URL =
    "https://raw.githubusercontent.com/lyidle/leafnote-desktop/main/plugins/catalog.tsv"

class Plugin
internal constructor(
    val id: String,
    val version: Int,
    val author: String,
    val name: String,
    val summary: String,
    val kind: String,
    val content: String,
    val local: Boolean,
) {
    internal fun sameSource(other: Plugin) =
        id == other.id && author == other.author && kind == other.kind && local == other.local

    internal fun newerThan(old: Plugin) = sameSource(old) && version > old.version

    internal fun matches(query: String): Boolean =
        query.trim().split(' ').all { word ->
            listOf(name, author, summary, id).any { it.contains(word, ignoreCase = true) }
        }

    internal fun row() =
        listOf(id, version.toString(), author, name, summary, kind, content).joinToString("\t")
}

private fun String.safe(max: Int) =
    isNotBlank() &&
        trim() == this &&
        length <= max &&
        none { it.isISOControl() || it in '\u202a'..'\u202e' || it in '\u2066'..'\u2069' }

private fun String.identifier() =
    length <= 64 &&
        contains('.') &&
        split('.').all {
            it.isNotEmpty() && it.all { c -> c in 'a'..'z' || c in '0'..'9' || c == '-' }
        }

internal fun readRow(row: String, local: Boolean): Plugin {
    val cells = row.split('\t', limit = 8)
    require(cells.size == 7)
    val version = cells[1].toInt()
    require(cells[0].identifier() && version > 0 && version.toString() == cells[1])
    require(cells[2].safe(40) && cells[3].safe(48) && cells[4].safe(160))
    require(cells[6].safe(8192) && cells[6].encodeToByteArray().size <= 8192)
    require(validPayload(cells[5], cells[6]))
    return Plugin(cells[0], version, cells[2], cells[3], cells[4], cells[5], cells[6], local)
}

internal fun parseCatalog(text: String, local: Boolean): Map<String, Plugin> {
    require(text.length <= CATALOG_LIMIT && text.encodeToByteArray().size <= CATALOG_LIMIT)
    val normalized = text.replace("\r\n", "\n")
    require('\r' !in normalized)
    val rows = normalized.removeSuffix("\n").lineSequence().iterator()
    require(rows.hasNext() && rows.next() == HEADER)
    val catalog = linkedMapOf<String, Plugin>()
    while (rows.hasNext()) {
        val plugin = readRow(rows.next(), local)
        require(catalog.size < 64 && catalog.put(plugin.id, plugin) == null)
    }
    require(catalog.isNotEmpty())
    return catalog
}
