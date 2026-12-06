package utils

import com.google.common.flogger.FluentLogger

/** Prints stars and stuff. Doesn't use logger for everything. */
class DownloaderPrinter(private val singleThreadedOutput: Boolean = false) {
    fun printPercentDonePrefix() {
        if (singleThreadedOutput) {
            print("% Done: ")
        }
    }

    fun printGettingInfoToConsole(name: String, connection: InternetResource) {
        if (singleThreadedOutput) {
            log.atInfo().log(
                """
    Getting $name
    Type: ${connection.contentType}
    Size: ${bytesFormat(connection.contentLength)}
    """.trimIndent()
            )
        } else {
            log.atInfo().log("Getting $name")
        }
    }

    /** Prints stars if single-threaded. Only uses System.out  */
    fun printStars(fileSize: Long, totalBytesRead: Int, starsPrinted: Int): Int {
        if (!singleThreadedOutput) {
            return 0
        }
        val bytesPerStar = fileSize / 10
        if (bytesPerStar < 1 || fileSize < 1 || totalBytesRead < 1) {
            return 0
        }
        val starsToHaveFloor = (totalBytesRead / bytesPerStar).toInt()
        if (starsPrinted < starsToHaveFloor) {
            print("*")
            System.out.flush()
            return starsPrinted + 1
        }
        return starsPrinted
    }

    // Print end of stars. only uses system.out.println
    fun printStarEnd() {
        if (singleThreadedOutput) {
            println()
        }
    }

    companion object {
        private val log = FluentLogger.forEnclosingClass()
        private fun bytesFormat(bytes: Long): String {
            return if (bytes < 1024) {
                "$bytes B"
            } else if (bytes < 1024 * 1024) {
                (bytes / 1024).toString() + " KiB"
            } else {
                (bytes / (1024 * 1024)).toString() + " MiB"
            }
        }
    }
}