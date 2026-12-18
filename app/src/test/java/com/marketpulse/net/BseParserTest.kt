package com.marketpulse.net

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class BseParserTest {

    private val sample = """
        {"Table":[
          {"NEWSSUB":"Acme Ltd - 500001 - Order win","HEADLINE":"Acme bags Rs 500 crore order",
           "NEWS_DT":"2026-12-11T14:30:15.123","ATTACHMENTNAME":"abc-123.pdf"},
          {"NEWSSUB":null,"HEADLINE":"Only a headline","NEWS_DT":"2026-12-11T09:00:00","ATTACHMENTNAME":""}
        ]}
    """.trimIndent()

    @Test
    fun parses_subject_headline_attachment_and_ist_time() {
        val items = BseParser.parse(sample)
        assertEquals(2, items.size)

        val first = items[0]
        assertEquals("Acme Ltd - 500001 - Order win", first.title)
        assertEquals("Acme bags Rs 500 crore order", first.description)
        assertEquals("https://www.bseindia.com/xml-data/corpfiling/AttachLive/abc-123.pdf", first.link)
        // 14:30:15.123 IST (UTC+05:30) is 09:00:15.123 UTC
        assertEquals(Instant.parse("2026-12-11T09:00:15.123Z").toEpochMilli(), first.publishedMillis)
    }

    @Test
    fun null_subject_falls_back_to_headline_and_default_link() {
        val second = BseParser.parse(sample)[1]
        assertEquals("Only a headline", second.title)
        assertEquals("", second.description)
        assertEquals("https://www.bseindia.com/corporates/ann.html", second.link)
    }

    @Test
    fun missing_table_gives_empty_list() {
        assertTrue(BseParser.parse("""{"Other":[]}""").isEmpty())
    }

    @Test
    fun recognises_only_the_bse_api_host() {
        assertTrue(BseParser.isBseUrl("https://api.bseindia.com/BseIndiaAPI/api/AnnSubCategoryGetData/w?pageno=1"))
        assertFalse(BseParser.isBseUrl("https://www.livemint.com/rss/markets"))
        assertFalse(BseParser.isBseUrl("not a url"))
    }
}
