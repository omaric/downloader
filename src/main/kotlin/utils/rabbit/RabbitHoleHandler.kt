package utils.rabbit

import main.Downloader
import main.InternetEater
import utils.HtmlReader
import utils.ResourceOpener.getReaderForLink
import utils.StringUtils
import java.io.IOException
import java.util.LinkedList
import java.util.Queue

/**
 * Handles rabbit holes in InternetEater. Specifiers should be in lower case for safety.
 * <br></br> Format: `[link] ([command] [specifier] (all)?)+`
 * <br></br> where specifier is a substring to locate the image, link, or thumb and
 * "all" means don't just stop at the first one we find.
 * <br></br> Sample: `http://url  dllink pic00 all`
 * <br></br> That goes to url, and downloads all files linked from that page with pic00 in the href.
 *
 *
 * Sample from InternetEater: `https://eho.org/?nw=always 4 thumb 1234 all dlimg neko`
 * <br></br>That goes to url, follows all thumbs with 1234 in the link, and downloads images with neko
 * in their location
 *
 *
 * "all" only works with thumb, dllink, dlthumb, and dlimg. Not page, or link.
 *
 *
 * Pages is just "link ... all" except it does the current page as well, and it searches by text,
 * not link. So: `https://fastboy.com 4 pages Next dlimg neko`
 * downloads the image with neko in the location at the first page, clicks Next, then downloads
 * the image with neko in that location, and keeps clicking Next until there is no more link
 * with an inner text of "Next".
 *
 *
 * Could make multithreaded at searching level.
 *
 * @author Omari
 * July 27 2015
 */
class RabbitHoleHandler {
    private val initialPage: String?

    /**
     * Immutable queue of commands
     */
    private val commandQueue: CommandTrioQueue
    private val downloader: Downloader

    constructor(argArray: List<String>, downloader: Downloader) {
        this.initialPage = argArray[0]
        this.commandQueue = createCommandQueue(argArray)
        this.downloader = downloader
    }

//    constructor(initial: String?, queue: CommandTrioQueue, downloader: Downloader) {
//        this.initialPage = initial
//        this.commandQueue = queue
//        this.downloader = downloader
//    }

    /**
     * Does everything.
     */
    @Throws(IOException::class)
    fun handle() {
        handle(commandQueue, initialPage)
        downloader.waitForThreadsToDie()
    }

    /** A bundle of vars to pass from handle to the subhandlers.  */
    private class RabbitPackage {
        var reader: HtmlReader? = null
        var specifier: String? = null
        var findAll: Boolean = false
        var thisPage: String? = null
        var nextCommands: CommandTrioQueue? = null
    }

    /**
     * Handle the rabbit hole. A subhandler handles the first command, and recurses on the rest of
     * the commands.
     *
     * @param commands our queue of commands, but not Initial
     * @param thisPage the current page we are on. Absolute link.
     * @throws IOException if there's any trouble reading webpages
     */
    // Visible for testing
    @Throws(IOException::class)
    fun handle(commands: CommandTrioQueue?, thisPage: String?) {
        if (commands!!.isEmpty()) {
            return  // End of the queue, nothing to do
        }

        checkNotNull(thisPage) { "thisPage is null" }

        // Get the element but don't remove it until the end; we might rerun these commands (PAGE)
        val ct = commands.element()
        newPage(thisPage).use { reader ->
            // Package all the arguments
            val pkg = RabbitPackage()
            pkg.reader = reader
            pkg.specifier = ct!!.specifier
            pkg.findAll = ct.findAll
            pkg.thisPage = thisPage
            pkg.nextCommands = commands.sublist()

            // Perform command
            when (ct.command) {
                CommandTrio.Command.FOLLOW_LINK -> {
                    followLink(pkg)
                    return
                }

                CommandTrio.Command.FOLLOW_THUMB -> {
                    followThumbs(pkg)
                    return
                }

                CommandTrio.Command.DL_LINK -> {
                    downloadLinks(pkg)
                    return
                }

                CommandTrio.Command.DL_THUMB -> {
                    downloadThumbs(pkg)
                    return
                }

                CommandTrio.Command.DL_IMG -> {
                    downloadImages(pkg)
                    return
                }

                CommandTrio.Command.PAGES -> {
                    pages(pkg)
                    return
                }
            } // end switch
        }
    }

    /***** Subhandlers  */
    /** Gets the matching link(s) on thisPage, absolutifies it, and calls handle with the next
     * commands and the matching link set to thisPage.  */
    @Throws(IOException::class)
    private fun followLink(pkg: RabbitPackage) {
        val links = RabbitHoleHelper.getLinks(pkg.reader, pkg.specifier, pkg.findAll)
        // Proactively close the reader. We don't need it anymore and we'll be opening other readers
        // before it's auto-closed.
        pkg.reader!!.close()

        if (links.isEmpty()) {
            println("FOLLOW_LINK: No getLinks found on " + pkg.thisPage)
        }
        for (link in links) {
            val absLink = StringUtils.absolutify(link, pkg.thisPage!!)
            if (InternetEater.downloadIndexHtml) {
                downloader.getIt(absLink)
            }
            // Do next command at the new page
            handle(pkg.nextCommands, absLink)
        }
    }

    /** Gets matching thumb(s) on this page and calls handle on all of them, one at a time.  */
    @Throws(IOException::class)
    private fun followThumbs(pkg: RabbitPackage) {
        val links = RabbitHoleHelper.getImgLinks(pkg.reader, pkg.specifier, pkg.findAll)
        pkg.reader!!.close()

        if (links.isEmpty()) {
            println("FOLLOW_THUMB: No getLinks found on " + pkg.thisPage)
        }
        for (link in links) {
            val absLink = StringUtils.absolutify(link, pkg.thisPage!!)
            if (InternetEater.downloadIndexHtml) { //debugging mode
                downloader.getIt(absLink)
            }
            handle(pkg.nextCommands, absLink)
        }
    }

    /** Gets the link(s) on this page that match the specifier and downloads them all. Then calls
     * handle with thisPage.  */
    @Throws(IOException::class)
    private fun downloadLinks(pkg: RabbitPackage) {
        val links = RabbitHoleHelper.getLinks(pkg.reader, pkg.specifier, pkg.findAll)
        pkg.reader!!.close()

        if (links.isEmpty()) {
            println("DL_LINK: No getLinks found on " + pkg.thisPage)
        }

        val absLinks: MutableList<String?> = StringUtils.absolutify(links, pkg.thisPage!!)
        downloader.getIt(absLinks)

        // Stay on same page
        handle(pkg.nextCommands, pkg.thisPage)
    }

    /** Gets the linked image(s) on this page that match the specifier and downloads them all. Then
     * calls handle with thisPage.  */
    @Throws(IOException::class)
    private fun downloadThumbs(pkg: RabbitPackage) {
        val links = RabbitHoleHelper.getImgLinks(pkg.reader, pkg.specifier, pkg.findAll)
        pkg.reader!!.close()

        if (links.isEmpty()) {
            println("DL_THUMB: No thumbs found on " + pkg.thisPage)
        }

        val absLinks: MutableList<String?> = StringUtils.absolutify(links, pkg.thisPage!!)
        downloader.getIt(absLinks)

        handle(pkg.nextCommands, pkg.thisPage)
    }

    /**
     * Gets the image(s) on the page that match the specifier and downloads them. Then calls
     * handle with thisPage.
     */
    @Throws(IOException::class)
    private fun downloadImages(pkg: RabbitPackage) {
        val links = RabbitHoleHelper.getImgSrc(pkg.reader, pkg.specifier, pkg.findAll)
        pkg.reader!!.close()

        if (links.isEmpty()) {
            println("DL_IMG: No images found on " + pkg.thisPage)
        }

        val absLinks = StringUtils.absolutify(links, pkg.thisPage!!)
        downloader.getIt(absLinks)

        handle(pkg.nextCommands, pkg.thisPage)
    }

    @Throws(IOException::class)
    private fun pages(pkg: RabbitPackage) {
        // First, get the next page.
        val nextPage = RabbitHoleHelper.getLinkByInnerHtml(pkg.reader, pkg.specifier)
        pkg.reader!!.close()

        // Then do this page
        println("Pages: Reanalyzing the current page.")

        // Handle this page with the actual command
        // This will reopen a link
        handle(pkg.nextCommands, pkg.thisPage) // god help me if you do page page

        // Next handle the next page
        if (nextPage.isEmpty()) {
            println("No next page found.")
            return
        }
        println("Pages: Found next page link.")
        if (InternetEater.downloadIndexHtml) { //debugging mode
            downloader.getItSingleThread(nextPage)
        }
        val absNextPage = StringUtils.absolutify(nextPage, pkg.thisPage!!)

        /*
     * Start over at PAGE with the next page using the same specifier.
     * This'll open a second reader to thisPage. We could've rewound thisPage but it's better to
     * be clear than efficient.
     */
        val repeatPageCommand = CommandTrio(CommandTrio.Command.PAGES, pkg.specifier, false)
        val commands = CommandTrioQueue.join(repeatPageCommand, pkg.nextCommands!!)
        handle(commands, absNextPage)
    }

    companion object {
        /**
         * Removes commands as we convert them from strings to commands and put them in the queue.
         */
        private fun createCommandQueue(argArray: List<String>): CommandTrioQueue {
            val argQueue: Queue<String?> = LinkedList<String?>(argArray)
            // The queue of String args
            // The CommandTrio queue we build
            val cqBuilder = LinkedList<CommandTrio?>()

            argQueue.remove() // Remove initialPage
            argQueue.remove() // Remove RABBIT HOLE enum

            while (!argQueue.isEmpty()) {
                val s = argQueue.remove()

                // Convert and validate command (can throw runtime exceptions)
                val c = CommandTrio.Command.argToCommand(s)

                // Consume rest of trio and add to queue
                val trio: CommandTrio = consumeStringCommand(c, argQueue)
                cqBuilder.add(trio)
            }

            return CommandTrioQueue.build(cqBuilder)
        }

        /**
         * Remove specifier and optional "all"
         */
        private fun consumeStringCommand(
            c: CommandTrio.Command,
            argQueue: Queue<String?>
        ): CommandTrio {
            if (argQueue.isEmpty()) {
                throw RuntimeException("Command $c didn't have specifier string after it.")
            }
            // Get specifier
            val specifier = argQueue.remove()

            // Get findAll if it exists
            var findAll = false
            if (!argQueue.isEmpty() && argQueue.element() == "all") {
                if (c == CommandTrio.Command.PAGES) {
                    throw RuntimeException("'page' doesn't work with 'all'")
                }
                argQueue.remove()
                findAll = true
            }
            return CommandTrio(c, specifier, findAll)
        }

        /**
         * Returns a reader to the page at the given absoluteUrl and logs. Doesn't return null, but can
         * throw.
         */
        @Throws(IOException::class)
        fun newPage(absoluteUrl: String): HtmlReader {
            println("Going to : $absoluteUrl")
            return getReaderForLink(absoluteUrl)
        }
    }
}
