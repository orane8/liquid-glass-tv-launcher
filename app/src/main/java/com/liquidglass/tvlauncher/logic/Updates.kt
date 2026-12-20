package com.liquidglass.tvlauncher.logic

const val DEFAULT_UPDATE_REPO = "orane8/liquid-glass-tv-launcher"

data class GithubRelease(val tag: String, val apkUrl: String?)

sealed interface UpdateSource {
    data class Github(val owner: String, val repo: String) : UpdateSource
    data class Direct(val url: String) : UpdateSource
    data object Invalid : UpdateSource
}

fun classifyUpdateSource(raw: String): UpdateSource {
    val text = raw.trim()
    if (text.isEmpty()) return UpdateSource.Github("orane8", "liquid-glass-tv-launcher")
    if (text.startsWith("http://") || text.startsWith("https://")) {
        val path = text.substringBefore('?').substringBefore('#')
        if (path.endsWith(".apk", ignoreCase = true)) return UpdateSource.Direct(text)
        val github = text.removePrefix("https://github.com/").removePrefix("http://github.com/")
        if (github != text) {
            val parts = github.trim('/').split('/').filter { it.isNotBlank() }
            if (parts.size >= 2) return githubRepo(parts[0], parts[1])
        }
        return UpdateSource.Invalid
    }
    val parts = text.trim('/').split('/').filter { it.isNotBlank() }
    if (parts.size >= 2) return githubRepo(parts[0], parts[1])
    return UpdateSource.Invalid
}

fun parseGithubRelease(json: String): GithubRelease? {
    val tag = jsonStringField(json, "tag_name") ?: return null
    val assetsAt = json.indexOf("\"assets\"")
    if (assetsAt < 0) return GithubRelease(tag, null)
    val arrayStart = json.indexOf('[', assetsAt)
    if (arrayStart < 0) return GithubRelease(tag, null)
    var index = arrayStart + 1
    while (index < json.length) {
        val char = json[index]
        if (char == ']') break
        if (char == '{') {
            val end = matchJsonObject(json, index)
            if (end < 0) break
            val obj = json.substring(index, end + 1)
            val name = jsonStringField(obj, "name").orEmpty()
            val url = jsonStringField(obj, "browser_download_url").orEmpty()
            if (name.endsWith(".apk", ignoreCase = true) || url.substringBefore('?').endsWith(".apk", ignoreCase = true)) {
                return GithubRelease(tag, url.ifBlank { null })
            }
            index = end + 1
        } else {
            index++
        }
    }
    return GithubRelease(tag, null)
}

fun isNewerVersion(remote: String, current: String): Boolean {
    val left = versionParts(remote)
    val right = versionParts(current)
    val count = maxOf(left.size, right.size)
    for (index in 0 until count) {
        val a = left.getOrElse(index) { 0 }
        val b = right.getOrElse(index) { 0 }
        if (a != b) return a > b
    }
    return false
}

private fun githubRepo(owner: String, repo: String): UpdateSource {
    val cleanRepo = repo.removeSuffix(".git")
    val ok = Regex("^[A-Za-z0-9_.-]+$")
    if (!ok.matches(owner) || !ok.matches(cleanRepo)) return UpdateSource.Invalid
    return UpdateSource.Github(owner, cleanRepo)
}

private fun versionParts(raw: String): List<Int> {
    val cleaned = raw.trim().removePrefix("v").removePrefix("V").substringBefore('-').substringBefore('+')
    if (cleaned.isBlank()) return emptyList()
    return cleaned.split('.').map { token -> token.takeWhile { it.isDigit() }.toIntOrNull() ?: 0 }
}

private fun jsonStringField(obj: String, key: String): String? {
    val needle = "\"$key\""
    val keyAt = obj.indexOf(needle)
    if (keyAt < 0) return null
    val colon = obj.indexOf(':', keyAt + needle.length)
    if (colon < 0) return null
    var index = colon + 1
    while (index < obj.length && obj[index].isWhitespace()) index++
    if (index >= obj.length || obj[index] != '"') return null
    index++
    val out = StringBuilder()
    while (index < obj.length) {
        val char = obj[index]
        if (char == '\\' && index + 1 < obj.length) {
            out.append(obj[index + 1])
            index += 2
            continue
        }
        if (char == '"') return out.toString()
        out.append(char)
        index++
    }
    return null
}

private fun matchJsonObject(json: String, start: Int): Int {
    var depth = 0
    var inString = false
    var escaped = false
    for (index in start until json.length) {
        val char = json[index]
        if (inString) {
            if (escaped) escaped = false
            else if (char == '\\') escaped = true
            else if (char == '"') inString = false
            continue
        }
        when (char) {
            '"' -> inString = true
            '{' -> depth++
            '}' -> {
                depth--
                if (depth == 0) return index
            }
        }
    }
    return -1
}
