package io.legado.app.utils

object LogRedactor {

    private const val SENSITIVE_KEYS =
        "x-api-key|api_key|apiKey|access_token|accessToken|refresh_token|refreshToken|password|passwd|secret|client_secret|api_secret"

    private val urlUserInfoRegex =
        Regex("""(?i)\b([a-z][a-z0-9+.-]*://)([^/\s:@?#]+):([^/\s@?#]*)@""")

    private val authHeaderRegex =
        Regex("""(?i)(["']?\b(?:Proxy-)?Authorization["']?\s*[:=]\s*["']?)(?:(Bearer|Basic|Token|Digest)\s+)?([^\r\n,;"'\}\]]+)""")

    private val quotedCookieRegex =
        Regex("""(?i)(["']\b(?:Set-)?Cookie["']\s*:\s*["'])([^"'\r\n]+)""")

    private val plainCookieRegex =
        Regex("""(?i)((?:^|[\s,{])(?:Set-)?Cookie\s*:\s*)(?!["'])(.+?)(?=(?:\s*,\s*(?:(?:Proxy-)?Authorization|(?:Set-)?Cookie|x-api-key)\s*:)|\r|\n|$)""")

    private val quotedSensitiveFieldRegex =
        Regex("""(?i)(["']?(?:$SENSITIVE_KEYS)["']?\s*[:=]\s*)(["'])([^"'\r\n]+)\2""")

    private val unquotedSensitiveFieldRegex =
        Regex("""(?i)(\b(?:$SENSITIVE_KEYS)\s*[:=]\s*)(?!["'])([^\s&;,\r\n\}\]"']+)""")

    private val apiKeyPrefixRegex =
        Regex("""(?<![A-Za-z0-9_-])(?:sk-[A-Za-z0-9_-]{8,}|AIza[0-9A-Za-z_-]{10,})""")

    fun redact(input: String): String {
        if (input.isEmpty()) return input
        var result = urlUserInfoRegex.replace(input) { "${it.groupValues[1]}***:***@" }
        result = authHeaderRegex.replace(result) { m ->
            val prefix = m.groupValues[1]
            val scheme = m.groupValues[2]
            if (scheme.isNotEmpty()) "$prefix$scheme ***" else "$prefix***"
        }
        result = quotedCookieRegex.replace(result) { "${it.groupValues[1]}***" }
        result = plainCookieRegex.replace(result) { "${it.groupValues[1]}***" }
        result = quotedSensitiveFieldRegex.replace(result) { m ->
            val quote = m.groupValues[2]
            "${m.groupValues[1]}$quote***$quote"
        }
        result = unquotedSensitiveFieldRegex.replace(result) { "${it.groupValues[1]}***" }
        result = apiKeyPrefixRegex.replace(result, "***")
        return result
    }

    fun redactThrowable(throwable: Throwable?): String? =
        throwable?.stackTraceToString()?.let(::redact)
}
