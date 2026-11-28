package utils.auto.finderstrat

import utils.auto.Solution
import java.util.ArrayList

class NoImages : Solution.FindImageStrategy {
    override fun getImages(): MutableList<String> = ArrayList<String>(0)

    companion object {
        @JvmField
        val NO_IMAGES: NoImages = NoImages()
    }
}
