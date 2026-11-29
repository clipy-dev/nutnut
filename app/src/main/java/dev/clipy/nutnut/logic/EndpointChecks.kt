package dev.clipy.nutnut.logic

enum class FieldError {
    NameBlank,
    ModelBlank,
    UrlBlank,
    UrlScheme,
    UrlHost,
    UrlQuery,
    KeyInvalid,
}

fun chatCompletionsUrl(base: String): String {
    return base.trim().trimEnd('/') + "/chat/completions"
}

fun validateProvider(name: String, baseUrl: String, model: String, apiKey: String): FieldError? {
    if (name.trim().isEmpty()) return FieldError.NameBlank
    if (model.trim().isEmpty()) return FieldError.ModelBlank
    if (apiKey.length > 4000 || apiKey.indexOf('\n') >= 0 || apiKey.indexOf('\r') >= 0) {
        return FieldError.KeyInvalid
    }
    val url = baseUrl.trim()
    if (url.isEmpty()) return FieldError.UrlBlank
    val uri = try {
        java.net.URI(url)
    } catch (_: Exception) {
        return FieldError.UrlScheme
    }
    val scheme = uri.scheme?.lowercase()
    if (scheme != "http" && scheme != "https") return FieldError.UrlScheme
    if (uri.host.isNullOrBlank()) return FieldError.UrlHost
    if (!uri.rawQuery.isNullOrEmpty() || uri.rawFragment != null) return FieldError.UrlQuery
    return null
}
