package main
import com.google.common.flogger.FluentLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import utils.DownloaderPrinter
import utils.InternetResource
import utils.RandomString
import utils.ResourceOpener
import java.io.BufferedReader
import java.io.File
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.InputStreamReader
import java.net.MalformedURLException
import java.net.URL
import java.util.Hashtable
import javax.net.ssl.SSLHandshakeException

/**
 * Async class for downloading things. After downloading, callers should wait for coroutines to
 * die, or the program will quit prematurely.
 * TODO Test
 */
class Downloader(
    private val overwriteFiles: OverwriteFiles,
    private val downloadIndexHtml: Boolean,
    private val isSingleThreaded: Boolean = false,
) {

    enum class ErrValue {
        OK,
        BAD_URL,

        /** The file already exists and we can't overwrite it.  */
        FILENAME_EXISTS,
        INPUT_ERROR,
        IO_ERROR,
        FILENAME_NEEDS_RENAMING,  // internal only
        SSL_ISSUE;

        /**
         * Shortcut for !this.equals(OK);
         */
        val isNotOk: Boolean
            get() = this != OK
    }

    /**
     * Tristate boolean
     */
    enum class OverwriteFiles {
        OVERWRITE,
        SKIP_FILE,
        ASK,

        /**
         * change the name of the file and try again. We use random strings to try.
         * TODO (nice): consider naming 001, 002... instead of random strings.
         */
        RANDOMIZE_FILENAME
    }

    private val runningJobs = mutableListOf<Job>()
    private val printer: DownloaderPrinter = DownloaderPrinter(isSingleThreaded)

    /** Safe, idempotent way to wait for all coroutines to die.  */
    fun waitForJobsToDie() {
        // Previously, we used a timeout to wait for jobs to finish. That seems unnecessary.
        // This is simpler (though it can block indefinitely).
        runBlocking {
            runningJobs.joinAll()
        }
    }

    /** Temporary method to get an index downloader, if enabled.  */
    fun getIndexIfEnabled(urlString: String) {
        if (downloadIndexHtml) {
            val temp = newIndexDownloader(isSingleThreaded)
            temp.getIt(urlString)
        }
    }

    /**
     * Download a bunch of getLinks at the same time.
     */
    fun getIt(links: List<String?>) {
        for (link in links) {
            getIt(link)
        }
    }

    /**
     * Creates a coroutine to download the item and add it to the queue. Call [waitForJobsToDie]
     * after you create all your coroutines to wait for them to finish. This is the main entry point
     * for downloading.
     */
    fun getIt(address: String?) {
        if (isSingleThreaded) {
            // Block until done. This is useful for debugging.
            runBlocking {
                downloadWithContext(address)
            }
            return
        }

        val job: Job = runBlocking {
            launch { downloadWithContext(address) }
        }
        runningJobs.add(job)
    }

    /** Download the thing at this link.  */
    private suspend fun downloadWithContext(link: String?) = withContext(Dispatchers.IO) {
         goToLinkAndDownload(link)
    }

    /**
     * Opens link and downloads the thing. Address must be valid. May ask for console input
     * when overwriting file.
     */
    private fun goToLinkAndDownload(link: String?): ErrValue {
        require(!link.isNullOrEmpty())
        try {
            ResourceOpener.getConnection(link)
                .use { connection -> return actuallyDownload(connection) }
        } catch (ioe: IOException) {
            log.atSevere().withCause(ioe).log()
            return ErrValue.IO_ERROR
        }
    }

    /** Get one thing. This method could still be broken up further.   */
    private fun actuallyDownload(connection: InternetResource): ErrValue {
        val url: String = connection.url

        // This could prevent double downloads if you replace false with a flag. Right now we usually
        // don't download anything with the same name as another thing, so no need.
        //    if (false &&  alreadyDownloaded.containsKey(url)) {
        //      return ErrValue.ALREADY_DOWNLOADED;
        //    }

        // Exit if dry run
        if (InternetEater.dryRun) {
            log.atInfo().log("Finished downloading $url")
            return ErrValue.OK
        }

        // Get name
        val name = getName(url, "index.html")
        // Get path and create if necessary
        val fullPath = getFullPath(name)
        val theFile = File(fullPath)
        val err = createOrOpenFile(theFile, fullPath, overwriteFiles)
        if (err.isNotOk) {
            return err
        }
        printer.printGettingInfoToConsole(name, connection)

        // long start = System.currentTimeMillis();
        // This could be moved into downloadBuffered or another
        try {
            FileOutputStream(theFile).use { foust ->
                connection.inputStream.use { ist: InputStream ->
                        val status = downloadBuffered(ist, connection.contentLength, foust)
                        if (status.isNotOk) {
                            return status
                        }
                    }
            }
        } catch (_: FileNotFoundException) {
            return ErrValue.FILENAME_NEEDS_RENAMING
        } catch (e: IOException) {
            // problem closing
            e.printStackTrace()
        }
        // long end = System.currentTimeMillis();
        // log.atSevere().log("Time took " + (end - start) + " millis");

        // Async output
        printAsyncFinished(name)
        synchronized(Downloader::class.java) { alreadyDownloaded.put(url, "downloaded") }
        return ErrValue.OK
    }

    /** Print a message when a download is finished, but only when using coroutines.  */
    private fun printAsyncFinished(name: String) {
        if (!isSingleThreaded) {
            println("Finished downloading $name")
        }
    }

    /**
     * Download the file and possibly print stars to the console.
     */
    private fun downloadBuffered(ist: InputStream,
        fileSize: Long,
        foust: FileOutputStream
    ): ErrValue {
        val byteMe = ByteArray(BYTES_SIZE)
        printer.printPercentDonePrefix()
        try {
            var bytesRead = ist.read(byteMe)
            var totalBytesRead = bytesRead
            var starsPrinted = 0
            // Read, check for EOF, write loop
            while (bytesRead != -1) {
                // Sometimes bytesRead is smaller than byteMe.length
                foust.write(byteMe, 0, bytesRead)
                bytesRead = ist.read(byteMe)
                totalBytesRead += bytesRead

                // Track progress in 10 *'s
                starsPrinted = printer.printStars(fileSize, totalBytesRead, starsPrinted)
            }
        } catch (e: IOException) {
            if (e is SSLHandshakeException) {
                println("SSL error")
                return ErrValue.SSL_ISSUE
            }
            //IMPROPER URL
            return ErrValue.BAD_URL
        }

        // End stars
        printer.printStarEnd()
        return ErrValue.OK
    }

    // Untested
    // Could be moved into a different class
    /** Gets the full path and makes the download folder if needed.  */
    private fun getFullPath(fullPath: String): String {
        var fullPath = fullPath
        fullPath = FOLDER + File.separatorChar + fullPath
        val folder = File(FOLDER)
        if (!folder.exists() || !folder.isDirectory) {
            folder.mkdir()
        }
        return fullPath
    }

    companion object {
        private val log = FluentLogger.forEnclosingClass()
        private const val FOLDER: String = "downloads"
        private const val BYTES_SIZE = 1024 * 500 // Currently 500 KiB
        // This is around the fastest found given that a bigger buffer is generally better,
        // but most images will be 500 KiB or smaller.

        /** Could be useful for getLinks with the same name, but different paths.  */
        private val alreadyDownloaded: Hashtable<String, String> = Hashtable<String, String>()


        /**
         * Creates a new Downloader just for downloading indices. Always overwrites. Make sure
         * downloading indices is enabled before calling this method.
         * TODO: Use singleton object!!
         */
        private fun newIndexDownloader(isSingleThreaded: Boolean) =
            Downloader(OverwriteFiles.OVERWRITE, true, isSingleThreaded)

        fun oldMain(args: Array<String>) {
            require(args.isNotEmpty()) { "Needs something to download!" }
            // Single-threaded when we enter from this class.
            val downloader = Downloader(OverwriteFiles.ASK, false)
            val err: ErrValue = downloader.goToLinkAndDownload(args[0])
            if (err == ErrValue.BAD_URL) {
                println("\nError: Bad URL")
            }
        }

        /**
         * Opens or creates a file, depending on the OverwriteFiles setting. Synchronized across all
         * threads with Java @Synchronized. Returns OK or an ErrValue.
         *
         *
         * We just want to make sure that two Downloaders don't
         * interleave their checking if a file exists and creation.
         * Synchronized on a static method for this reason.
         */
        @Synchronized
        private fun createOrOpenFile(theFile: File, fullPath: String,
            overwriteFiles: OverwriteFiles
        ): ErrValue {
            val value = createNewFileOrCheckIfOverwriteIsOkay(theFile, fullPath, overwriteFiles)
            if (value == ErrValue.FILENAME_NEEDS_RENAMING) {
                try {
                    createNewFileWithRandSuffix(theFile)
                } catch (_: IOException) {
                    return ErrValue.IO_ERROR
                }
            } else if (value == ErrValue.FILENAME_EXISTS) {
                return ErrValue.FILENAME_EXISTS
            }
            return ErrValue.OK
        }

        /**
         * Creates a new file if the file doesn't exist. If it does exist, return an error if
         * overwriteFiles is NO or is ASK and the user types no. Should be only called in synchronized
         * blocks to ensure two Downloaders don't write to the same file.
         */
        private fun createNewFileOrCheckIfOverwriteIsOkay(theFile: File, filename: String,
            overwriteFiles: OverwriteFiles
        ): ErrValue {
            if (theFile.exists()) {
                when (overwriteFiles) {
                    OverwriteFiles.ASK -> {
                        println("Overwrite $filename? (Y or N)")
                        try {
                            BufferedReader(InputStreamReader(System.`in`)).use { reader ->
                                val shouldOverwriteFile: Boolean =
                                    reader.readLine().equals("y", ignoreCase = true)
                                if (!shouldOverwriteFile) {
                                    return ErrValue.FILENAME_EXISTS
                                }
                            }
                        } catch (_: IOException) {
                            log.atSevere().log("Could not read console input.")
                            return ErrValue.INPUT_ERROR
                        }
                    }

                    OverwriteFiles.RANDOMIZE_FILENAME -> {
                        return ErrValue.FILENAME_NEEDS_RENAMING
                    }

                    OverwriteFiles.SKIP_FILE -> {
                        // Don't overwrite file
                        return ErrValue.FILENAME_EXISTS
                    }

                    OverwriteFiles.OVERWRITE -> {} // else we overwrite file
                } // else we overwrite file
            }
            try {
                theFile.createNewFile()
            } catch (_: IOException) {
                return ErrValue.IO_ERROR
            }
            return ErrValue.OK
        }

        /**
         * Creates a new file with a unique random string suffix. Use when trying to create a file that
         * already exists.
         *
         * @return null if problem
         */
        private fun createNewFileWithRandSuffix(theFile: File): File {
            var theFile = theFile
            val rand = RandomString(5)
            val name = getPreExtension(theFile.name) // name without extension
            val extension = getExtension(theFile.name)
            val folder = theFile.parent
            var newFile: File
            var generatedName: String
            do {
                generatedName = name + " (" + rand.nextString() + ")" + extension
                newFile = File("$folder/$generatedName")
            } while (newFile.exists()) // This is probably finite
            log.atInfo().log("$name$extension will be downloaded as $generatedName")
            theFile = newFile
            theFile.createNewFile() // can throw
            return theFile
        }

        /**
         * Returns filename, given a URL. Returns default value if no filename was found.
         */
        private fun getName(address: String?, defaultValue: String): String {
            val url: URL = try {
                URL(address)
            } catch (_: MalformedURLException) {
                return ""
            }
            val path = url.path // get rid of protocol, query params, etc.
            val lastSlash = path.lastIndexOf('/')
            var name: String
            name = if (lastSlash != -1) {
                // keep last bit of path (e.g. last bit of  f/d/index.html)
                path.substring(lastSlash + 1)
            } else {
                // if path has no slashes, keep the whole path (impossible?)
                path
            }

            // if we have "" now, just use default
            if (name.isEmpty()) {
                name = defaultValue
            }
            return name
        }

        /** Returns alpeh/jimmy for alpeh/jimmy.png  */
        private fun getPreExtension(filename: String): String {
            val dot = filename.lastIndexOf('.')
            return if (dot == -1) filename else filename.substring(0, dot)
        }

        /** Returns .jpg for a.jpg.  */
        private fun getExtension(filename: String): String {
            val dot = filename.lastIndexOf('.')
            return if (dot == -1) "" else filename.substring(dot)
        }
    }
}