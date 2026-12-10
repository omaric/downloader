package main

import com.google.common.flogger.FluentLogger
import utils.ResourceOpener
import utils.auto.AutomatedHandler
import utils.rabbit.RabbitHoleHandler
import java.io.IOException
import java.net.CookieHandler
import java.net.CookieManager
import java.net.CookiePolicy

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
        /** Use intelligence (not gen AI) to download. Type 1. Default. */
        AUTOMATED,

        /**
         * A page that has image getLinks to image getLinks (matching a certain string) until we get to a
         * thumbnail page. Format:
         *
         * {link} 2 thumb 26601
         */
        RABBIT_HOLE,

        /** A web page that contains a bunch of images, no getLinks. Type 3 (unavailable) */
        PAGE_OF_IMAGES,

        /**
         *  A web page that contains a bunch of small images that link to larger images. Type 4.
         * (unavailable)
         */
        THUMBNAIL_PAGE,

        /**
         * A web page that contains a bunch of small images that link to another web page containing the
         * larger images. Type 5 (unavailable)
         */
        THUMBNAILS_TO_HTML_PAGE;


        companion object {
            /** Returns the page type, or the default if null. */
            fun fromOrdinalString(str: String?): PageType {
                if (str == null) {
                    // Default
                    return AUTOMATED
                }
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

    /** Constructor for AutomatedHandler  */
    internal constructor(auto: AutomatedHandler) : this(
        auto.origUrl,
        PageType.AUTOMATED,
        null,
        null,
        null,
        auto.downloader,
        auto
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

    /**
     * Get eatin'.
     */
    @Throws(Exception::class)
    fun grab() {
        // Download the first page for debugging if index downloads are enabled.
        downloader.getIndexIfEnabled(urlString)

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
        /** Turns on single threaded downloading. Use -s.  */
        private var singleThreaded: Boolean = false

        /** Downloads pages that we visit. Use -d.  */
        private var downloadIndexHtml: Boolean = false

        /** Convert HTTPS to HTTP. Useful on some sites. -t  */
        // terminateSsl is now handled in ResourceOpener, so this is just a flag for the user to see.

        /** Don't actually download anything. Use -n or --dry_run. Doesn't download index.html.  */
        private var dryRun: Boolean = false

        /** Reject invalid TLS certificates. Use -c; defaults to accepting all certificates. */
        private var rejectInvalidCerts: Boolean = false

        private fun createDownloader(): Downloader {
            return Downloader(
                Downloader.OverwriteFiles.SKIP_FILE, downloadIndexHtml, singleThreaded, dryRun
            )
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
            val instance = try {
                returnEater(args)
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
        private fun returnEater(argsAndFlags: Array<String>): InternetEater {
            val justArgs: List<String> = setFlagsAndReturnArgs(argsAndFlags)

            if (justArgs.isEmpty()) {
                throw Exception("No arguments provided")
            }

            val urlString = justArgs[0]
            val pageType = PageType.fromOrdinalString(justArgs.getOrNull(1))
            return when (pageType) {
                PageType.RABBIT_HOLE -> buildRabbitHoleHandlerEater(urlString, justArgs)
                PageType.AUTOMATED -> buildAutomatedHandler(urlString, justArgs)
                else -> throw IllegalArgumentException("Unsupported page type")
            }
        }

        /**
         * Gets all the InternetEater constant flags in any order. Removes the flags from the list
         * of args and returns the rest of the args.
         */
        private fun setFlagsAndReturnArgs(args: Array<String>): List<String> {
            val options = mutableListOf<String>()
            val argList = mutableListOf<String>()
            var terminateSsl = false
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
            ResourceOpener.configure(rejectInvalidCerts, terminateSsl)
            return argList
        }

        /** Build an InternetEater that uses RabbitHoleHandler.  */
        @Throws(Exception::class)
        private fun buildRabbitHoleHandlerEater(
            urlString: String,
            args: List<String>
        ): InternetEater {
            require(args.size >= 3) { "3+ args must be supplied for rabbit hole page type." }

            val sharedDownloader = createDownloader()
            val rhh = RabbitHoleHandler(args, sharedDownloader)
            return InternetEater(urlString, sharedDownloader, rhh)
        }

        private fun buildAutomatedHandler(
            urlString: String,
            args: List<String>
        ): InternetEater {
            require(args.size in 1..2) { "Number of args are wrong" }

            val sharedDownloader = createDownloader()
            val automatedHandler = AutomatedHandler(urlString, sharedDownloader)
            return InternetEater(automatedHandler)
        }
    }
}
