package utils.rabbit

import java.lang.IllegalArgumentException
import java.lang.StringBuilder
import java.util.Arrays
import java.util.function.Supplier


/**
 * Groups a command with a string that specifies which link/image to find and a boolean telling
 * whether to apply this command to all things on the page that match the specifier or just the
 * first one. Immutable.
 */
class CommandTrio(val command: Command, val specifier: String?, val findAll: Boolean) {
    /**
     * A RabbitHoleHandler command. Tells the handler what to do next.
     *
     *
     * Someday we might have an end marker.
     */
    enum class Command(private val value: String) {
        /**
         * Do the following commands on the current page and also follow getLinks
         * whose TEXT matches the specifier, then repeat the commands on each
         * new page
         */
        PAGES("pages"),
        FOLLOW_LINK("link"),  // Follow a link. Specifier matches link (href).
        FOLLOW_THUMB("thumb"),  // Follow a linked image. Specifier matches src.
        DL_LINK("dllink"),  // Download the file at the link. Specifier matches link.

        /**
         *
         */
        DL_THUMB("dlthumb"),  // Download the file at the linked image. Specifier matches link.
        DL_IMG("dlimg"); // Download an image on a page. Specifier matches src.

        companion object {
            /**
             * Convert String arg to command. Throws exceptions for Initial or if arg doesn't match any
             * Command values. This would be more efficient as a hash map, but then I couldn't use streams.
             */
            fun argToCommand(s: String?): Command {
                // Get stream of enums
                val commandStream = Arrays.stream(values())
                // Find the command that matches s
                return commandStream
                    .filter { e: Command? -> e!!.value.equals(s, ignoreCase = true) }
                    .findAny()
                    .orElseThrow(
                        Supplier { IllegalArgumentException("Argument $s is not a valid Command.") })
            }
        }
    }

    override fun toString(): String {
        val sb = StringBuilder("$command $specifier")
        if (findAll) {
            sb.append(" ALL")
        }
        return sb.toString()
    }
}
