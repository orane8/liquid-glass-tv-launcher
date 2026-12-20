package com.liquidglass.tvlauncher.logic

enum class HeroArtKind { BACKDROP, POSTER, LOGO }

data class HeroArtSource(val url: String, val kind: HeroArtKind)

private val tmdbSize = Regex("""https://image\.tmdb\.org/t/p/(?:w\d+|original)/""", RegexOption.IGNORE_CASE)
private val lowTmdb = Regex("""/t/p/(?:w92|w154|w185|w300|w342)/""", RegexOption.IGNORE_CASE)

/**
 * Hover and hero artwork, in the order it should be tried.
 * High-res backdrops come first, then the title's own art, then its poster.
 * Bundled wallpapers and generated covers are never part of this list.
 */
fun usableArtUri(url: String?): Boolean {
    val clean = url?.trim().orEmpty()
    return clean.startsWith("http://") || clean.startsWith("https://") ||
        clean.startsWith("content://") || clean.startsWith("file://")
}

fun isLowResArt(url: String?): Boolean {
    val clean = url?.trim().orEmpty()
    if (clean.isEmpty()) return true
    if (clean.startsWith("content://") || clean.startsWith("file://")) return true
    if (clean.contains("/poster/small", ignoreCase = true)) return true
    if (clean.contains("/background/small", ignoreCase = true)) return true
    if (lowTmdb.containsMatchIn(clean)) return true
    return false
}

fun sizedTmdbUrl(url: String, size: String): String {
    val clean = url.trim()
    if (!clean.contains("image.tmdb.org/t/p/", ignoreCase = true)) return clean
    return tmdbSize.replace(clean, "https://image.tmdb.org/t/p/$size/")
}

fun highResBackdropUrl(url: String?, size: String = "w1280"): String? {
    val clean = url?.trim().orEmpty()
    if (!usableArtUri(clean)) return null
    if (clean.contains("image.tmdb.org", ignoreCase = true)) return sizedTmdbUrl(clean, size)
    if (clean.contains("/background/", ignoreCase = true)) return crispBackdropUrl(clean)
    return clean
}

fun highResPosterUrl(url: String?): String? {
    val clean = url?.trim().orEmpty()
    if (!usableArtUri(clean)) return null
    if (clean.contains("image.tmdb.org", ignoreCase = true)) return sizedTmdbUrl(clean, "w500")
    if (clean.contains("/poster/", ignoreCase = true)) return crispPosterUrl(clean)
    return clean
}

fun landscapeArtUrl(background: String?, poster: String?, imdbId: String?): String? {
    val sized = highResBackdropUrl(background, "w780")
    if (sized != null && !isLowResArt(background)) return sized
    val id = imdbKey(imdbId, imdbId)
    if (id != null) return "https://images.metahub.space/background/large/$id/img"
    if (sized != null) return sized
    return highResPosterUrl(poster) ?: posterUrl(poster, imdbId)
}

fun logoUrl(imdbId: String?): String? {
    val id = imdbKey(imdbId, imdbId) ?: return null
    return "https://images.metahub.space/logo/medium/$id/img"
}

fun heroArtSources(background: String?, poster: String?, imdbId: String?): List<HeroArtSource> {
    val id = imdbKey(imdbId, imdbId)
    val out = ArrayList<HeroArtSource>(7)
    fun add(url: String?, kind: HeroArtKind) {
        val clean = url?.trim().orEmpty()
        if (!usableArtUri(clean)) return
        if (out.any { it.url == clean }) return
        out += HeroArtSource(clean, kind)
    }
    val own = background?.trim().orEmpty()
    if (usableArtUri(own) && !isLowResArt(own)) add(highResBackdropUrl(own, "w1280"), HeroArtKind.BACKDROP)
    if (id != null) {
        add("https://images.metahub.space/background/large/$id/img", HeroArtKind.BACKDROP)
        add("https://images.metahub.space/background/medium/$id/img", HeroArtKind.BACKDROP)
    }
    if (usableArtUri(own)) add(own, HeroArtKind.BACKDROP)
    add(highResPosterUrl(poster), HeroArtKind.POSTER)
    if (id != null) add("https://images.metahub.space/poster/large/$id/img", HeroArtKind.POSTER)
    return out
}

fun posterUrl(poster: String?, imdbId: String?): String? =
    heroArtSources(null, poster, imdbId).firstOrNull { it.kind == HeroArtKind.POSTER }?.url

fun heroCacheKey(url: String): String = "hero-url:$url"

/** Drops a finished bitmap when focus has already moved to another title. */
class ArtFocusGate {
    private var generation = 0
    private var itemId: String? = null

    fun begin(itemId: String): Int {
        this.itemId = itemId
        generation += 1
        return generation
    }

    fun current(itemId: String, token: Int): Boolean = token == generation && this.itemId == itemId
}
