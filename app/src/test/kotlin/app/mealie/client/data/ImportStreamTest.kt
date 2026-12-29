package app.mealie.client.data

import app.mealie.client.R
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Test

class ImportStreamTest {
    private fun events(stream: String) = buildList {
        readImportEvents(Buffer().writeUtf8(stream)) { add(it) }
    }

    @Test
    fun `reads progress and result, skipping keep-alives and unknown events`() {
        assertEquals(
            listOf(ImportEvent.Progress("Reading page"), ImportEvent.Done("soup")),
            events(
                ": ping\n\n" +
                    "event: progress\r\ndata: {\"message\": \"Reading page\"}\r\n\r\n" +
                    "event: other\ndata: {}\n\n" +
                    "event: progress\ndata: not json\n\n" +
                    "event: done\ndata: {\"slug\":\ndata: \"soup\"}\n\n"
            ),
        )
    }

    @Test
    fun `an error always has a text`() {
        assertEquals(
            listOf(
                ImportEvent.Failed(plain("No recipe found")),
                ImportEvent.Failed(txt(R.string.import_failed_generic)),
            ),
            events(
                "event: error\ndata: {\"message\": \"No recipe found\"}\n\n" +
                    "event: error\ndata: {\"message\": null}\n\n"
            ),
        )
    }
}
