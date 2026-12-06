package main

import com.google.common.flogger.FluentLogger
import kotlinx.coroutines.runBlocking
import utils.auto.AutomatedHandler
import utils.rabbit.RabbitHoleHandler
import java.io.IOException
import java.net.CookieHandler
import java.net.CookieManager
import java.net.CookiePolicy
import java.util.Scanner

/**
 * Grabs a bunch of images on a page, or linked from a central page somehow. Basically an internet
 * browser. This is the class you want. Local filesystem can be used by starting the URL with
 * "file:///".
 *
 *
 * The option flags (-s -d -l -t) come first (before, say, Rabbit args).
 *
 * Copyright 2026 Omari Christian
 * License: Apache 2.0
 */
fun main(args: Array<String>) {
    InternetEater.main(args)
}

class InternetEater private constructor(
    private val urlString: String,
    private val pageType: PageType,
    /** The URL pattern to match for a linking image. Used in thumb to HTML page  */
    private val thumbLinkPattern: String?,
    private val imgSrcPattern: String?,
    rhh: RabbitHoleHandler?,
    private val downloader: Downloader,
    private val auto: AutomatedHandler?
) {
    /**
     * The different types of pages that contain images
     */
    enum class PageType {
        /** A web page that contains a bunch of images, no getLinks. Type 1 (unavailable) */
        PAGE_OF_IMAGES,

        /**
         *  A web page that contains a bunch of small images that link to larger images. Type 2.
         * (unavailable)
         */
        THUMBNAIL_PAGE,

        /**
         * A web page that contains a bunch of small images that link to another web page containing the
         * larger images. (unavailable)
         */
        THUMBNAILS_TO_HTML_PAGE,

        /**
         * A page that has image getLinks to image getLinks (matching a certain string) until we get to a
         * thumbnail page. Format:
         *
         * {link} 4 thumb 26601
         */
        RABBIT_HOLE,

        /**  Use intelligence (not gen AI) to download.  */
        AUTOMATED;


        companion object {
            fun fromOrdinalString(str: String): PageType {
                val ordinal = str.toInt() - 1
                require(ordinal >= 0) { "Page type starts at 1." }
                require(ordinal < entries.size)
                return entries[ordinal]
            }
        }
    }

    private val rabbitHoleHandler: RabbitHoleHandler? = rhh

    /** Base constructor.  */
    init {
        staticInit()
    }

    /** Constructor for pages of images or thumb pages.  */
    internal constructor(urlString: String, pageType: PageType) : this(
        urlString,
        pageType,
        null,
        null,
        null,
        createDownloader(),
        null
    )

    /** Constructor for thumbs to HTML page  */
    internal constructor(
        urlString: String,
        thumbLinkPattern: String?,
        imgSrcPattern: String?
    ) : this(
        urlString, PageType.THUMBNAILS_TO_HTML_PAGE, thumbLinkPattern, imgSrcPattern, null,
        createDownloader(), null
    )

    /** Constructor for Rabbit hole handler  */
    internal constructor(urlString: String, downloader: Downloader, rhh: RabbitHoleHandler) : this(
        urlString,
        PageType.RABBIT_HOLE,
        null,
        null,
        rhh,
        downloader,
        null
    )

    internal constructor(auto: AutomatedHandler) : this(
        auto.origUrl,
        PageType.AUTOMATED,
        null,
        null,
        null,
        auto.downloader,
        auto
    )

    /**
     * Get a reader to the URL and look for either pictures on the page, or pictures that are linked
     * to something.
     */
    @Throws(Exception::class)
    fun grab() {
        if (downloadIndexHtml) {
            // download first page for debugging
            // TODO: Use the proper public method for this!!
            runBlocking { downloader.downloadWithContext(urlString) }
        }

        if (pageType == PageType.RABBIT_HOLE) {
            rabbitHoleHandler!!.handle()
            return
        } else if (pageType == PageType.AUTOMATED) {
            auto!!.handle()
            return
        }

        throw UnsupportedOperationException("Unsupported page type: $pageType")
    }

    companion object {
        val log: FluentLogger = FluentLogger.forEnclosingClass()
        // TODO Only used in downloader. Make it a flag in downloader and remove it from here.
        /** turns on single threaded downloading. Use -s.  */
        var singleThreaded: Boolean = false
            private set
        // TODO Make function to always download with OverwriteFiles.
        //   make static and thread safe
        /** Downloads pages that we visit. Use -d.  */
        var downloadIndexHtml: Boolean = false
            private set

        /** Convert HTTPS to HTTP. Useful on some sites. -t  */
        var terminateSsl: Boolean = false
            private set

        /** Don't actually download anything. Use -n or --dry_run. Doesn't download index.html.  */
        var dryRun: Boolean = false
            private set

        /** Reject invalid TLS certificates. Use -c; defaults to accepting all certificates. */
        var rejectInvalidCerts: Boolean = false
            private set

        private fun createDownloader(): Downloader {
            return Downloader(Downloader.OverwriteFiles.OVERWRITE)
        }

        /** Initialize cookie handling.  */
        private fun staticInit() {
            // Auto Handle cookies... this is global
            val manager = CookieManager()
            manager.setCookiePolicy(CookiePolicy.ACCEPT_ALL)
            CookieHandler.setDefault(manager)
        }

        /* Main */
        @Throws(IOException::class)
        fun main(args: Array<String>) {
            val instance: InternetEater
            try {
                instance = getArgs(args)
            } catch (e: Exception) {
                println("Problem parsing args: " + e.message)
                e.printStackTrace()
                return
            }
            try {
                instance.grab()
            } catch (e: Exception) {
                println("Exception.")
                e.printStackTrace()
                return
            }

            instance.downloader.waitForJobsToDie()
            println("\nDone.")
        }

        /** Grab or solicit args from console.  */
        @Throws(Exception::class)
        private fun getArgs(argsAndFlags: Array<String>): InternetEater {
            val justArgs: List<String> = getFlagsAndReturn(argsAndFlags)

            if (justArgs.isEmpty()) {
                return solicitArgsFromConsole()
            }

            if (justArgs.size < 2) {
                throw Exception("Too few args. Give a URL and page type")
            }

            val urlString = justArgs[0]
            return when (PageType.fromOrdinalString(justArgs[1])) {
                PageType.RABBIT_HOLE -> buildRabbitHoleHandlerEater(urlString, justArgs)
                PageType.AUTOMATED -> buildAutomatedHandler(urlString, justArgs)
                else -> throw IllegalArgumentException("Unsupported page type")
            }
        }

        /**
         * Gets all the InternetEater constant flags in any order. Removes the args so that we can
         * continue to parse the rest of the arguments in order
         */
        private fun getFlagsAndReturn(args: Array<String>): List<String> {
            val options = mutableListOf<String>()
            val argList = mutableListOf<String>()
            for (arg in args) {
                when (arg) {
                    "-n", "--dry-run" -> {
                        dryRun = true
                        options.add("Dry Run")
                        continue
                    }

                    "-d", "--download-index" -> {
                        downloadIndexHtml = true
                        options.add("Download Index")
                        continue
                    }

                    "-s", "--single-threaded" -> {
                        singleThreaded = true
                        options.add("Single Threaded")
                        continue
                    }

                    "-t", "--terminate-ssl" -> {
                        terminateSsl = true
                        options.add("Terminating SSL")
                        continue
                    }

                    "-c", "--reject-invalid-certs" -> {
                        rejectInvalidCerts = true
                        options.add("Rejecting Invalid Certificates")
                        continue
                    }

                    else -> argList.add(arg)
                }
            }

            if (options.isNotEmpty()) {
                log.atInfo().log("Options: " + options.joinToString(", "))
            }
            return argList
        }




        /** Ask and consume arguments from console.  */
        private fun solicitArgsFromConsole(): InternetEater {
            val `in` = Scanner(System.`in`)
            print("URL: ")
            val urlString = `in`.nextLine()
            println(
                ("Page style "
                    + "(1 = Page of images, 2 = Thumbnails,"
                    + " 3 = Thumbs to an HTML page, 4 = Rabbit hole,"
                    + " 5 = AI): ")
            )
            val pageType: PageType = PageType.fromOrdinalString(`in`.nextLine())
            if (pageType == PageType.THUMBNAILS_TO_HTML_PAGE || pageType == PageType.PAGE_OF_IMAGES) {
                return InternetEater(urlString, pageType)
            }

            if (pageType == PageType.RABBIT_HOLE) {
                TODO("Cannot handle rabbit hole") // solicitRHHandler(urlString)
            }

            if (pageType == PageType.AUTOMATED) {
                val downloader = Downloader(Downloader.OverwriteFiles.SKIP_FILE)
                return InternetEater(AutomatedHandler(urlString, downloader))
            }

            print("Thumbnail link pattern: ")
            val thumbLinkPattern = `in`.nextLine()
            print("Image src pattern: ")
            val imgSrcPattern = `in`.nextLine()

            return InternetEater(urlString, thumbLinkPattern, imgSrcPattern)
        }


        /** Build an InternetEater that uses RabbitHoleHandler.  */
        @Throws(Exception::class)
        private fun buildRabbitHoleHandlerEater(
            urlString: String,
            args: List<String>
        ): InternetEater {
            require(args.size >= 3) { "3+ args must be supplied for rabbit hole page type." }

            val sharedDownloader = Downloader(Downloader.OverwriteFiles.SKIP_FILE)
            val rhh = RabbitHoleHandler(args, sharedDownloader)
            return InternetEater(urlString, sharedDownloader, rhh)
        }

        private fun buildAutomatedHandler(
            urlString: String,
            args: List<String>
        ): InternetEater {
            require(args.size == 2) { "Number of args are wrong" }

            val sharedDownloader = Downloader(Downloader.OverwriteFiles.SKIP_FILE)
            val automatedHandler = AutomatedHandler(urlString, sharedDownloader)
            return InternetEater(automatedHandler)
        }
    }
}
