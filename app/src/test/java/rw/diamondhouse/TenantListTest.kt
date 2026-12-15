package rw.diamondhouse

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import rw.diamondhouse.data.WordFile
import rw.diamondhouse.domain.Rooms
import rw.diamondhouse.domain.TenantList
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.time.LocalDate
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Made-up tenants, written with the same kinds of mistakes as the manager's list. */
class TenantListTest {
    private val head = listOf("", "NO", "ROOMS", "NAMES", "COMPANY NAME", "TEL NUMBERS ", "AMOUNT", "TIN NUMBERS", "MUS PAY ON")
    private fun row(room: String, name: String, company: String, phone: String, amount: String, tin: String, due: String) =
        listOf("", "1", room, name, company, phone, amount, tin, due)
    private val table = listOf(
        head,
        row("A1", "Sample One", "Lake Shop LTD / ", "0780000001", "250,000frw", "100000001", "5/12 / "),
        row("A2", "Sample Two", "…….", "0780000002 /0780000002", "370,00Ofrw", "….", "20/12"),
        row("A3", "STOCK", "…", "……", "…", "…", "…"),
        row("B3(P)", "Sample Four", "…", "0780000004          0780000005", "500,00frw", "", "01,12"),
        row("", "Sample Five ", "Hill Cafe", "07800000066", "1,000,000 frw", "", "15/15"),
        row("D", "Sample Six", "", "0780000007", "200,000FRW", "", "130,000frw"),
        row("C2-6(p)", "Sample Seven", "", "", "170,000frrw", "", ""),
        row("", "", "", "", "", "", ""),
    )
    private val start = LocalDate.of(2026, 12, 1)
    private val end = LocalDate.of(2027, 12, 31)
    private val rows = TenantList.read(table, companyFirst = true, start, end)!!

    @Test fun readsACleanRow() {
        val r = rows[0]
        assertEquals(emptyList<String>(), r.checks)
        assertNull(r.draft.problem())
        assertEquals(listOf("Lake Shop LTD", "Sample One", "0780000001", "100000001", "A1"), r.draft.run { listOf(name, contact, phone, tin, rooms) })
        assertEquals(250_000L, r.draft.rent)
        assertEquals(5, r.draft.dueDay)
    }

    @Test fun flagsWhatIsUnclearAndNeverGuessesAnAmount() {
        assertEquals(7, rows.size)
        assertEquals(370_000L, rows[1].draft.rent)
        assertEquals(listOf("Amount says \"370,00Ofrw\""), rows[1].checks)
        assertEquals("Sample Two", rows[1].draft.name)
        assertNull(rows[3].draft.rent)
        assertEquals(listOf("Amount says \"500,00frw\""), rows[3].checks)
        assertEquals("0780000005", rows[3].draft.otherPhone)
        assertEquals(1, rows[3].draft.dueDay)
        assertEquals(listOf("No room in the file", "Due date says \"15/15\"", "Phone number has 11 digits"), rows[4].checks)
        assertEquals(listOf("Room is only \"D\"", "Due date says \"130,000frw\""), rows[5].checks)
        assertEquals(listOf("No due date in the file"), rows[6].checks)
        assertEquals(170_000L, rows[6].draft.rent)
    }

    @Test fun aRoomWithNothingElseIsLeftOut() {
        assertTrue(rows[2].skipped)
        assertEquals(listOf(true), rows.filter { it.skipped }.map { it.checks.isEmpty() })
    }

    @Test fun notATenantTable() = assertNull(TenantList.read(listOf(listOf("Item", "Price")), true, start, end))

    @Test fun roomLabels() {
        assertEquals(listOf("A1", "B3(p)"), Rooms.split("a1, b3 (P), A1,"))
        assertEquals(listOf("A1", "A2", "A10", "B1", "C2(p)", "C10-11(p)"), listOf("C10-11(p)", "A10", "B1", "A2", "C2(p)", "A1").sortedWith(Rooms.order))
    }

    private fun docx(xml: String): ByteArray = ByteArrayOutputStream().also { out ->
        ZipOutputStream(out).use { it.putNextEntry(ZipEntry("word/document.xml")); it.write(xml.toByteArray()) }
    }.toByteArray()

    @Test fun readsTheTableInAWordFile() {
        val cell = { s: String -> "<w:tc><w:p><w:r><w:t>$s</w:t></w:r></w:p></w:tc>" }
        val xml = "<w:document xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\"><w:body><w:tbl><w:tr>" +
            cell("A1") + "<w:tc><w:p><w:r><w:t>078</w:t></w:r><w:r><w:t>1</w:t></w:r></w:p><w:p><w:r><w:t>079</w:t></w:r></w:p></w:tc>" +
            "</w:tr></w:tbl></w:body></w:document>"
        assertEquals(listOf(listOf(listOf("A1", "0781  079"))), WordFile.tables(docx(xml).inputStream()))
        assertThrows(IOException::class.java) { WordFile.tables("not a zip".byteInputStream()) }
        assertThrows(IOException::class.java) { WordFile.tables(docx("<!DOCTYPE a [<!ENTITY b \"c\">]><a/>").inputStream()) }
        assertThrows(IOException::class.java) { WordFile.tables(docx("<a>").inputStream()) }
    }
}
