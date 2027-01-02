package de.meinstundenplan.app.data.network

import okhttp3.ResponseBody

/** Limit the decompressed response, even when Content-Length is absent or misleading. */
internal fun ResponseBody.readLimited(maxBytes: Long): String {
    require(maxBytes > 0)
    val source = source()
    source.request(maxBytes + 1)
    require(source.buffer.size <= maxBytes) { "Serverantwort ist zu groß." }
    return string()
}
