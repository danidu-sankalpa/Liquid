package com.danidu.ytplayer

import android.net.Uri

private val ID_RE = Regex("^[\\w-]{11}$")

/**
 * Accepts watch?v=, youtu.be/, /shorts/, /embed/, /live/, m. / music. hosts,
 * or a bare 11-character video id. Returns null when the text isn't a YouTube video link.
 */
fun parseVideoId(input: String): String? {
  val s = input.trim()
  if (ID_RE.matches(s)) return s

  val withScheme =
    if (s.startsWith("http://", ignoreCase = true) || s.startsWith("https://", ignoreCase = true)) s
    else "https://$s"
  val uri = Uri.parse(withScheme)
  val host = uri.host
    ?.lowercase()
    ?.removePrefix("www.")
    ?.removePrefix("m.")
    ?.removePrefix("music.")
    ?: return null
  val segs = uri.pathSegments

  val id: String? = when (host) {
    "youtu.be" -> segs.firstOrNull()
    "youtube.com", "youtube-nocookie.com" -> when {
      segs.firstOrNull() == "watch" -> uri.getQueryParameter("v")
      segs.size >= 2 && segs[0] in setOf("embed", "shorts", "live", "v") -> segs[1]
      else -> null
    }
    else -> null
  }
  return id?.takeIf { ID_RE.matches(it) }
}
