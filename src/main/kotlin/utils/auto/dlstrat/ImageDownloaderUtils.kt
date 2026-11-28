package utils.auto.dlstrat

import utils.HtmlUtils.grabAttribute
import utils.ResourceOpener.getReaderForLink
import java.io.IOException

/** Utils for download strategies. */
// The kotlinic way is not to wrap utilities in a class, object, or companion object.
// Let's try that.
//object ImageDownloaderUtils {
// TODO: Move this to a module that is centrally located.
/** Gets relative image sources from all images on the page. Never returns null.  */
@Throws(IOException::class)
fun getImagesOnPage(url: String): MutableList<String> {
    getReaderForLink(url).use { reader -> // get all images on page
        val relImages = mutableListOf<String>()
        var tag = reader.getNextImgTag()
        while (tag.isNotEmpty()) {
            val src = grabAttribute(tag, "src")
            if (src != null) {
                relImages.add(src)
            }
            tag = reader.getNextImgTag()
        }
        return relImages
    }
}
//}
