package utils

import utils.HtmlUtils.grabHrefFromLinkTag
import utils.HtmlUtils.isCloseATag
import utils.HtmlUtils.isImageDivTag
import utils.HtmlUtils.readTagTitle
import utils.ResourceOpener.closeQuietly
import java.io.IOException

/** Utils for finding images in HTML.  */
object ImageFinderUtils {
    /**
     * Gets all the linked images on the page (must be an a link containing an img tag). Can't return
     * null.
     */
    @Throws(IOException::class)
    fun getImgLinks(reader: HtmlReader): MutableList<String> {
        var aTag: String
        val links: MutableList<String> = ArrayList()
        try {
            // while (get open a tag not null) getNextOpenLinkTag
            while ((reader.getNextOpenLinkTag().also { aTag = it }).isNotEmpty()) {
                // while (get nextTag not null) getNextTag
                var nextTag: String
                while ((reader.getNextTagInclCloseTags().also { nextTag = it }).isNotEmpty()) {
                    // if next tag is img it's img link, add and break
                    if (readTagTitle(nextTag).equals("img", ignoreCase = true)) {
                        val link = grabHrefFromLinkTag(aTag)
                        if (!link.isNullOrEmpty()) {
                            links.add(link)
                        }
                        break
                    } else if (isImageDivTag(nextTag)) {
                        // That one site uses div tags for images
                        val link = grabHrefFromLinkTag(aTag)
                        if (!link.isNullOrEmpty()) {
                            links.add(link)
                        }
                        break
                    } else if (isCloseATag(nextTag)) {
                        // else if tag is close-a, we're done with this loop, break
                        break
                    }
                }
            }
            return links
        } finally {
            closeQuietly(reader)
        }
    }
}
