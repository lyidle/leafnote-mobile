package org.leafnote.mobile.core

internal fun validPayload(kind: String, content: String) =
    kind == "template" && '!' !in content && '<' !in content

fun renderTemplate(content: String, date: String, time: String) =
    content.replace("\\n", "\n").replace("{{date}}", date).replace("{{time}}", time)
