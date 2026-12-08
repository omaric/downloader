package utils.auto.finderstrat

import utils.auto.Solution
import java.net.URI

class NoImages : Solution.FindImageStrategy {
    override fun getList() = mutableListOf<URI>()

    companion object {
        @JvmField
        val NO_IMAGES: NoImages = NoImages()
    }
}
