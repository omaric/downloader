package utils

import java.io.BufferedReader
import java.io.Closeable
import java.io.IOException
import java.io.Reader

/**
 * Closeable HTML stream. Faster than any library. Uses closeQuietly to close.
 *
 * @date Jul 7, 2014
 */
class HtmlReader internal constructor(charReader: Reader) : Closeable {
    // BufferedReader's constructor isn't that smart, so if the argument is already a
    // BufferedReader, just use that instead of creating a reader to a reader.
    private val reader: BufferedReader = if (charReader is BufferedReader)
        charReader as BufferedReader
    else
        BufferedReader(charReader)
    private val contentLength: Long = -1

    /** Return next link tag or empty   */
    @Throws(IOException::class)
    fun getNextOpenLinkTag(): String {
        var tag = getNextTag(false)
        while (tag.isNotEmpty() && !HtmlUtils.readTagTitle(tag).equals("a", true)) {
            tag = getNextTag(false)
        }
        return tag // may be empty
    }

    /**
     * Return the next open link tag, followed by its inner HTML and the close link tag. This will
     * not handle comments in the contents well. Throws IOException if close tag not found. Returns
     * empty string if no more getLinks found.
     *
     *
     *
     * i.e. `<a href="pop"><!--FUUUUCK-->thing</a>` will break this.
     */
    @Throws(IOException::class)
    fun getNextWholeLink(): String {
        val openTag = this.getNextOpenLinkTag()
        if (openTag.isEmpty()) return ""
        val rest = getAllToCloseLinkTag()
        return openTag + rest
    }

    /** Return next img tag or empty  */
    @Throws(IOException::class)
    fun getNextImgTag(): String {
        var tag = getNextTag(false)
        while (tag.isNotEmpty() && !HtmlUtils.readTagTitle(tag).equals("img", true)) {
            tag = getNextTag(false)
        }
        return tag // may be empty
    }

    @Throws(IOException::class)
    fun getNextTagInclCloseTags(): String {
        /**
         * Returns next tag, or empty string. Includes close tags.
         */
        return getNextTag(true)
        }

    /**
     * Returns next tag, or empty string.
     */
    // visible for testing
    @Throws(IOException::class)
    fun getNextTag(closeTagsToo: Boolean): String {
        var c: Char
        while ((readChar().also { c = it }) != (-1).toChar()) {
            if (c == '<') {
                // Possible tag found. Start saving it and read more.
                val tag = StringBuilder(c.toString())

                // check for comments or close tags
                if (peekString("!") || (peekString("/") && !closeTagsToo)) {
                    val itemFound: Boolean
                    if (peekString("!")) {
                        // This is a comment or <!doctype
                        if (!peekString("!--")) {
                            // not a html comment, just doctype.
                            itemFound = findAndConsumeNext(">")
                        } else {
                            // It's not a doctype, it's a comment
                            itemFound = findAndConsumeNext("-->")
                        }
                    } else {
                        // This is a close tag (when close tags not allowed)
                        itemFound = findAndConsumeNext(">")
                    }
                    if (!itemFound) {
                        return "" //eof
                    }

                    // No EOF, go back to tag searching
                } else {
                    // It's a valid tag. Tack on the char and then read whole thing.
                    while ((readChar().also { c = it }) != (-1).toChar()) {
                        // todo (nice): Ignore > in quotes by checking for unclosed double quotes (")
                        //  and then not stopping until unescaped.
                        // This would speed up things, but I bet it's rarely used.
                        tag.append(c)
                        if (c == '>') { // did we tack on >? Then we're done
                            return tag.toString()
                        }
                    }
                    return "" //eof before the >
                }
            }
        }

        return "" // no tags found
    }

    /** Find the gateway link. Returns empty string if not found.  */
    @Throws(IOException::class)
    fun getNextSelfLinkWithQuery(origUrl: String): String {
        var tag: String

        // Maybe the orig has a query
        val origQuery = origUrl.indexOf('?')
        while ((this.getNextOpenLinkTag().also { tag = it }).isNotEmpty()) {
            val link: String = HtmlUtils.grabHrefFromLinkTag(tag) ?: continue
            val query = link.indexOf('?')
            if (query == -1) {
                // Not a query
                continue
            }

            val linkMinusQuery = link.substring(0, query)
            // This doesn't account for slashes and paths but maybe that's intentional
            if (linkMinusQuery == origUrl) {
                return link
            } else if (origQuery != -1) {
                if (linkMinusQuery == origUrl.substring(0, origQuery)) {
                    // in this case we need to go to the gateway to set cookies
                    // and return origUrl
                    return link
                }
            }
        }

        return ""
    }

    /** Find the next page link. Returns null string if not found, never empty.  */
    @Throws(IOException::class)
    fun getNextArrowLink(): String? {
        var wholeLink: String

        while ((this.getNextWholeLink().also { wholeLink = it }).isNotEmpty()) {
            val innerHtml: String? = HtmlUtils.grabInnerHtmlFromWholeLink(wholeLink)
            if (innerHtml != null && (innerHtml == "&gt;" || innerHtml == ">")) {
                // get link
                return HtmlUtils.grabHrefFromLinkTag(wholeLink)?.ifEmpty { null }
            }
        }

        return null
    }

    /** Uses closeQuietly to close  */
    override fun close() {
        ResourceOpener.closeQuietly(this.reader)
    }

    /**
     * Read a character, or -1 if EOF. Throws IOException if error.
     */
    @Throws(IOException::class)
    fun readChar(): Char {
        return reader.read().toChar()
    }

    /**
     * See if a String is the next few chars. s must not be empty.
     */
    @Throws(IOException::class)
    fun peekString(s: String): Boolean {
        val len = s.length
        reader.mark(len)
        try {
            val buffer = CharArray(len)
            val result = reader.read(buffer)
            if (result == -1 || result < len) {
                return false
            }
            val sBuffer = String(buffer)
            return s == sBuffer
        } finally {
            reader.reset()
        }
    }

    /**
     * Find and consume the next s in the stream. If s does not occur, the entire stream will be read.
     * Return true if it was found, false if the entire stream was read. Arguments must be non-null.
     */
    @Throws(IOException::class)
    fun findAndConsumeNext(s: String): Boolean {
        val firstChar = s.get(0)
        val restString = s.substring(1) // might be empty

        // To be efficient, just read until we find the first char. Then use peek
        // to see if we found the rest of the string, if there is any more to the string.
        var c = readChar()
        while (c != (-1).toChar()) {
            if (c == firstChar) {
                if (restString.isEmpty()) {
                    return true // already read past
                } else if (peekString(restString)) {
                    // Read the rest of the string into a buffer, then discard it
                    val cbuf = CharArray(restString.length)
                    reader.read(cbuf)
                    return true
                }
            }
            c = readChar()
        }

        // never found
        return false
    }

    /**
     * Returns a string containing everything to `</a>`, or throws IO exception if not found.
     */
    @Throws(IOException::class)
    private fun getAllToCloseLinkTag(): String {
        val builder = StringBuilder()

        var c = readChar()
        while (c != (-1).toChar()) {
            builder.append(c)
            if (c == '<') {
                if (peekString("/a>")) {
                    // this is the end
                    val cbuf = CharArray(3)
                    reader.read(cbuf)
                    val sbuf = String(cbuf)
                    builder.append(sbuf)
                    return builder.toString()
                }
            }
            c = readChar()
        }

        throw IOException("Stream ended")
    }
}
