package utils

import java.net.URI
import java.util.Locale

/** Returns the last number in a string, or an empty string. */
fun getLastNumberInString(str: String): String {
    for (to in str.length - 1 downTo 0) {
        if (Character.isDigit(str[to])) {
            var from = to - 1
            while (from >= 0 && Character.isDigit(str[from])) {
                from--
            }
            return str.substring(from + 1, to + 1)
        }
    }
    return ""
}

/** Checks whether a URI has an image extension. */
fun isImage(uri: URI): Boolean {
    val path = uri.path.lowercase(Locale.getDefault())
    return path.endsWith(".png") || path.endsWith(".jpeg") || path.endsWith(".jpg") ||
        path.endsWith(".gif") || path.endsWith(".webp")
}

