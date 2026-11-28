package main
/*
 Downloads whatever.
 If no name is given, "index.html" is assumed.
 */
import com.google.common.flogger.FluentLogger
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
import java.util.*
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLHandshakeException


/**
 * Thread-safe class for downloading things. After downloading, callers should wait for threads to
 * die, or the program will hang.
 * Consider writing more tests.
 * Downloads HTTPS without verifying certificates.
 * numThreads is ignored if SINGLE_THREADED is on. SINGLE_THREADED is set by InternetEater.
 */
class Downloader private constructor(overwriteFiles: OverwriteFiles, var numThreads: Int) {

    enum class ErrValue {
        OK, BAD_URL,

        /** The file exists and we can't overwrite it.  */
        FILENAME_EXISTS,
        SIZE_INCORRECT,
        INPUT_ERROR,
        IO_ERROR,
        FILENAME_NEEDS_RENAMING,  // internal only
        ALREADY_DOWNLOADED,
        SSL_ISSUE;

        /**
         * Shortcut for this.equals(OK);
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
         * TODO (nice) consider naming 001, 002... instead of random strings.
         */
        RANDOMIZE_FILENAME
    }

    private val overwriteFiles: OverwriteFiles
    // TODO: Use coroutines
    private var threadPool: ExecutorService

    /** Create a Downloader with the default number of threads. Always set to OVERWRITE when saving an index file.  */
    constructor(overwriteFiles: OverwriteFiles) : this(overwriteFiles, -1)

    /** ignores numThreads if SINGLE_THREADED is on  */
    init {
        if (SINGLE_THREADED) {
            numThreads = 1
        } else if (numThreads == -1) {
            numThreads = DEFAULT_THREAD_NUM
        }
        this.overwriteFiles = overwriteFiles
        threadPool = Executors.newFixedThreadPool(numThreads)
    }

    /** Safe, idempotent way to wait for threads to die.  */
    fun waitForThreadsToDie() {
        if (threadPool.isShutdown) {
            return
        }
        // Tell threads to execute/finish if they haven't started already.
        threadPool.shutdown()
        try {
            // Wait a month for the jobs to finish
            // it's unlikely we'll wait the full time, either because it will get shut nicely after
            // a few minutes or because nobody wants to wait a month and we'll kill it, so there's
            // no point of examining result of await termination
            threadPool.awaitTermination(2000000L, TimeUnit.SECONDS)
        } catch (_: InterruptedException) {
            threadPool.shutdownNow() // Force kill
            println("Sigterm sent.")
        }
    }

    /**
     * Download a bunch of getLinks at the same time.
     * TODO: Delete this
     */
    fun getIt(links: List<String?>) {
        for (link in links) {
            getIt(link)
        }
    }

    /**
     * Create a thread to download the item and add it to the queue.  Queue can only run N items at
     * once. Call [.waitForThreadsToDie] after you are done downloading.
     */
    fun getIt(address: String?) {
        // TODO: Pass in single-threaded as a parameter instead of using a static variable.
        if (InternetEater.singleThreaded) {
            getItSingleThread(address)
            return
        }
        val t = createDownloadThread(address)
        threadPool.execute(t)
    }

    /** Download the thing at this link  */
    private fun createDownloadThread(link: String?): Thread {
        val runner = Runnable {
            val err: ErrValue = getItSingleThread(link)
            if (err.isNotOk) {
                val name = " for " + getName(link, "")
                println("Error " + err.name + name)
            }
        }
        return Thread(runner, "DownloadThread" + Random().nextInt(10000))
    }

    /**
     * Download the thing at address. Address must be valid. May ask for console input
     * when overwriting file.
     */
    fun getItSingleThread(address: String?): ErrValue {
        require(!address.isNullOrEmpty())
        try {
            ResourceOpener.getConnection(address)
                .use { connection -> return getItSingleThread(connection) }
        } catch (ioe: IOException) {
            log.atSevere().withCause(ioe).log()
            return ErrValue.IO_ERROR
        }
    }

    /** Get one thing. This method could still be broken up further.   */
    private fun getItSingleThread(connection: InternetResource): ErrValue {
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
        PRINTER.printGettingInfoToConsole(name, connection)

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

        // Multithreaded output
        printMultithreadedFinished(name)
        synchronized(Downloader::class.java) { alreadyDownloaded.put(url, "downloaded") }
        return ErrValue.OK
    }

    private fun printMultithreadedFinished(name: String) {
        if (!SINGLE_THREADED) {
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
        PRINTER.printPercentDonePrefix()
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
                starsPrinted = PRINTER.printStars(fileSize, totalBytesRead, starsPrinted)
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
        PRINTER.printStarEnd()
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
        private const val DEFAULT_THREAD_NUM = 60
        private const val FOLDER: String = "downloads"
        private const val BYTES_SIZE = 1024 * 500 // Currently 500 KiB
        // This is around the fastest found given that a bigger buffer is generally better,
        // but most images will be 500 KiB or smaller.

        /** Could be useful for getLinks with the same name, but different paths.  */
        private val alreadyDownloaded: Hashtable<String, String> = Hashtable<String, String>()
        private val SINGLE_THREADED: Boolean = InternetEater.singleThreaded
        private val PRINTER: DownloaderPrinter = DownloaderPrinter(SINGLE_THREADED)

        /** Creates a Downloader just for downloading indices. Always overwrites.  */
        fun newIndexDownloader(): Downloader {
            return Downloader(OverwriteFiles.OVERWRITE)
        }

        @JvmStatic
        fun main(args: Array<String>) {
            require(args.isNotEmpty()) { "Needs something to download!" }
            // Single threaded when we enter from this class.
            val downloader = Downloader(OverwriteFiles.ASK)
            val err: ErrValue = downloader.getItSingleThread(args[0])
            if (err == ErrValue.BAD_URL) {
                println("\nError: Bad URL")
            }
        }

        /**
         * Opens or creates a file, depending on the OverwriteFiles setting. Synchronized across all
         * threads. Returns OK or an ErrValue.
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