package main

import main.Downloader.OverwriteFiles
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import utils.InternetResource
import java.io.ByteArrayInputStream
import java.io.File
import java.util.UUID

class DownloaderTest {
    @Test
    fun `download writes resource contents to file`() {
        val filename = "downloader-test-${UUID.randomUUID()}.txt"
        val contents = "fake download contents".toByteArray()
        val outputFile = File("downloads", filename)
        val resource = InternetResource(
            "https://example.com/$filename",
            ByteArrayInputStream(contents),
            contents.size.toLong(),
            "text/plain",
        )
        val downloader = Downloader(OverwriteFiles.SKIP_FILE, false, isSingleThreaded = true)

        try {
            assertEquals(Downloader.ErrValue.OK, downloader.download(resource))
            assertArrayEquals(contents, outputFile.readBytes())
        } finally {
            outputFile.delete()
        }
    }

}