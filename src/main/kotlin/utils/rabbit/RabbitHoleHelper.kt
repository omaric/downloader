package utils.rabbit

import utils.HtmlReader
import utils.HtmlUtils.grabAttribute
import utils.HtmlUtils.grabHrefFromLinkTag
import utils.HtmlUtils.grabInnerHtmlFromWholeLink
import utils.HtmlUtils.readTagTitle
import utils.ResourceOpener.closeQuietly
import java.io.IOException

/** Utility class for RabbitHoleHandler.
 * TODO Add tests  */
object RabbitHoleHelper {
    /**
     * Returns the (possibly partial) link on the given page that matches the specifier, or empty.
     * If findAll, all getLinks on the page are returned. No dupes. Closes reader. Reader can't be null.
     */
    @Throws(IOException::class)
    fun getLinks(reader: HtmlReader, specifier: String, findAll: Boolean): MutableList<String?> {
        // Find text getLinks
        var tag: String
        val links: MutableList<String?> = ArrayList<String?>()
        try {
            while ((reader.getNextOpenLinkTag().also { tag = it }).isNotEmpty()) {
                // See if it matches specifier
                val link = grabHrefFromLinkTag(tag)
                if (link != null && link.contains(specifier) && !links.contains(link)) {
                    links.add(link)
                    if (!findAll) {
                        break
                    }
                }
            }
            return links
        } finally {
            closeQuietly(reader)
        }
    }

    /**
     * Returns the first link on the given page whose inner HTML matches the specifier, or empty
     * string. Closes reader.
     */
    @Throws(IOException::class)
    fun getLinkByInnerHtml(reader: HtmlReader, specifier: String): String? {
        // Find text getLinks
        var tag: String
        try {
            while ((reader.getNextWholeLink().also { tag = it }).isNotEmpty()) {
                // See if it matches TEXT specifier
                val innerHtml = grabInnerHtmlFromWholeLink(tag)
                if (innerHtml != null && innerHtml.contains(specifier)) {
                    // get link
                    return grabHrefFromLinkTag(tag)
                }
            }
            return ""
        } finally {
            closeQuietly(reader)
        }
    }

    /**
     * Returns the (possibly partial) image link on the given page that matches the specifier or
     * empty list. If findAll, all image getLinks on the page are returned. Closes reader. Reader can't
     * be null.
     */
    @Throws(IOException::class)
    fun getImgLinks(reader: HtmlReader, specifier: String, findAll: Boolean): MutableList<String?> {
        var tags: MutableList<String>?
        val links: MutableList<String?> = ArrayList()
        try {
            while ((getNextOpenLinkWithAnotherTag(reader).also { tags = it }) != null) {
                // tags can't be null here, but the compiler doesn't know that
                val tag = tags!![0]
                val nextTag = tags[1]
                if (readTagTitle(nextTag).equals("img", ignoreCase = true)) {
                    // It is a thumbnail. See if it matches specifier.
                    val link = grabHrefFromLinkTag(tag)
                    if (link!!.contains(specifier)) {
                        links.add(link)
                        if (!findAll) {
                            break
                        }
                    }
                }
            }
            return links
        } finally {
            closeQuietly(reader)
        }
    }

    /**
     * Returns the (possibly partial) source of the image on the page that matches the specifier or
     * null. If findAll, all image sources on the page are returned. Closes reader.
     */
    @Throws(IOException::class)
    fun getImgSrc(reader: HtmlReader, specifier: String, findAll: Boolean): MutableList<String?> {
        var tag: String
        val imgSources: MutableList<String?> = ArrayList<String?>()
        try {
            while ((reader.getNextImgTag().also { tag = it }).isNotEmpty()) {
                val imgSrc = grabAttribute(tag, "src")
                if (imgSrc != null && imgSrc.contains(specifier)) {
                    imgSources.add(imgSrc)
                    if (!findAll) {
                        break
                    }
                }
            }
            return imgSources
        } finally {
            closeQuietly(reader)
        }
    }

    /**
     * getNextOpenLinkTag and followed by another tag. Neither tag can be empty. This helper function
     * does NOT close reader.
     *
     * @return both tags, or null
     */
    @Throws(IOException::class)
    fun getNextOpenLinkWithAnotherTag(reader: HtmlReader): MutableList<String>? {
        val tag = reader.getNextOpenLinkTag()
        if (tag.isEmpty()) {
            return null
        }
        // It's a link. See if it's a thumbnail (image link).
        val nextTag = reader.getNextTagInclCloseTags() // catch close link tags
        if (nextTag.isEmpty()) {
            return null
        }
        val toReturn: MutableList<String> = ArrayList<String>(2)
        toReturn.add(tag)
        toReturn.add(nextTag)
        return toReturn
    }
}
