package io.kstreamer.io

/** Tiny URL helpers (no java.net dependency, so this stays multiplatform-friendly). */
object Urls {
    /**
     * Resolve [ref] against [base] the way a browser would for the common HLS cases:
     * absolute URLs are returned as-is, root-relative (`/x`) are resolved against the
     * host, and plain relative refs are resolved against the base's directory.
     */
    fun resolve(base: String, ref: String): String {
        if (ref.startsWith("http://") || ref.startsWith("https://")) return ref
        val schemeEnd = base.indexOf("://")
        if (schemeEnd < 0) return ref
        val afterScheme = schemeEnd + 3
        val pathStart = base.indexOf('/', afterScheme)
        val origin = if (pathStart < 0) base else base.substring(0, pathStart)
        if (ref.startsWith("/")) return origin + ref
        val dir = base.substring(0, base.lastIndexOf('/').coerceAtLeast(afterScheme - 1) + 1)
        return dir + ref
    }
}
