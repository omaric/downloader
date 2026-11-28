package utils

import java.io.IOException
import java.util.*
import java.util.regex.Pattern

/** Utilities for reading HTML pages.  */
// TODO Consider moving to top-level functions.
object HtmlUtils {
    /**
     * Gets the next open `a` tag that contains another tag. Returns the a tag and the next tag.
     * Could be moved to reader.
     */
    // visible for testing
    // currently unused
    @Throws(IOException::class)
    fun getNextOpenLinkWithAnotherTag(reader: HtmlReader): MutableList<String?>? {
        val tag = reader.getNextOpenLinkTag()
        if (tag.isEmpty()) {
            return null
        }
        // It's a link. See if it's a thumbnail (image link).
        val nextTag = reader.getNextTagInclCloseTags() // catch close link tags
        if (nextTag.isEmpty()) {
            return null
        }
        val toReturn: MutableList<String?> = ArrayList<String?>(2)
        toReturn.add(tag)
        toReturn.add(nextTag)
        return toReturn
    }

    /**
     * Grab attribute, like id. Assumes quotes like attr="" or attr=''. attr must be in lower case.
     * We want to capture the attr="value" in <tag attr="value" attr2='111' [></tag>/]>
     * regex: " ([\w]*=\"[^\"]*")| ([\w]*=\'[^']*')".
     * In Java String syntax that's " ([\\w]*=\\\"[^\\\"]*\")| ([\\w]*=\\'[^']*')"
     * If attribute missing, returns null.
     */
    fun grabAttribute(linkTag: String, attr: String): String? {
        val attrValueRegex = " (\\w*=\\\"[^\\\"]*\")| (\\w*=\\'[^']*')"
        val pattern = Pattern.compile(attrValueRegex)
        val matcher = pattern.matcher(linkTag)
        while (matcher.find()) {
            // groupCount is always 2, but this will be future-proof and applicable to other
            // regex patterns
            for (groupNum in 1..matcher.groupCount()) {
                val attributeAndVal = matcher.group(groupNum)
                if (attributeAndVal != null && attributeAndVal.lowercase(Locale.getDefault())
                        .startsWith(attr)
                ) {
                    // Value might contain =. Find the first one to get the value in quotes.
                    val indexOfEquals = attributeAndVal.indexOf('=')
                    val valueInQuotes = attributeAndVal.substring(indexOfEquals + 1)
                    // Remove the quotes (single or double) and return
                    return valueInQuotes.substring(1, valueInQuotes.length - 1)
                }
            }
        }

        return null
    }

    /**
     * Grab the link from a link tag or a "whole" link. Right carats '>' in tags will mess this up.
     * Might return null.
     */
    fun grabHrefFromLinkTag(linkTag: String): String? {
        // Let's only shorten getLinks that are whole getLinks
        var linkTag = linkTag
        if (linkTag.contains("</a>")) {
            val carat = linkTag.indexOf('>') // hopefully this is the end of the open tag
            // discard everything after the open tag
            linkTag = linkTag.substring(0, carat + 1)
        }
        return grabAttribute(linkTag, "href")
    }

    /**
     * Returns inner HTML of a whole link, like "milk" in "[milk](hotcoffee.html)" or null.
     * Could return empty string.
     */
    fun grabInnerHtmlFromWholeLink(wholeLink: String): String? {
        val endOpenLink = wholeLink.indexOf(">")
        if (endOpenLink == -1) return null
        val startCloseLink = wholeLink.indexOf("</a>", endOpenLink)
        if (startCloseLink == -1) return null

        return wholeLink.substring(endOpenLink + 1, startCloseLink)
    }

    /**
     * Read the tag title i.e. a in <a> and </a>. Tag must be in valid format.
     */
    fun readTagTitle(tag: String): String {
        // Start after close tag if close tag
        // otherwise start after '<'
        val start: Int = if (tag.startsWith("</")) {
            2
        } else {
            1
        }
        val index = tag.indexOf(' ')
        if (index == -1) { // no spaces/attributes (i.e. <p>)
            return tag.substring(start, tag.length - 1) //remove brackets
        } else {
            return tag.substring(start, index)
        }
    }

    /** Returns true if a closing link tag ().  */
    fun isCloseATag(nextTag: String): Boolean {
        return nextTag.equals("</a>", ignoreCase = true)
    }

    private fun isDivTag(nextTag: String): Boolean {
        return readTagTitle(nextTag).equals("div", ignoreCase = true)
    }

    fun isImageDivTag(nextTag: String): Boolean {
        return isDivTag(nextTag) && nextTag.contains("url(")
    }

    // This is unused and can be deleted
    fun grabUrlFromImageDivTag(divTag: String): String? {
        val style = grabAttribute(divTag, "style")
        if (style != null && !style.contains("url(")) {
            throw RuntimeException("Couldn't find url")
        }
        val regex = "url\\(([^\\)]+)\\)"
        val pattern = Pattern.compile(regex)
        val matcher = pattern.matcher(style)
        if (matcher.find()) {
            return matcher.group(1)
        }
        throw RuntimeException("url not found!")
    }
}
