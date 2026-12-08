package utils.auto.finderstrat

import utils.auto.Solution

class NoImages : Solution.FindImageStrategy {
    override fun getList() = mutableListOf<String>()

    companion object {
        @JvmField
        val NO_IMAGES: NoImages = NoImages()
    }
}
