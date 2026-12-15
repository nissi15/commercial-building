package rw.diamondhouse.data

import org.w3c.dom.Element
import org.w3c.dom.Node
import org.xml.sax.SAXException
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory

/** Reads the tables in a Word file (.docx). The file is a zip; the text is in word/document.xml. */
object WordFile {
    private const val LIMIT = 10_000_000

    /** Each table as rows of cell texts. Throws [IOException] if this is not a Word file. */
    fun tables(input: InputStream): List<List<List<String>>> {
        val xml = document(input)
        // A Word file never declares entities. Refusing them keeps a bad file from expanding in memory.
        if (String(xml, Charsets.ISO_8859_1).contains("<!DOCTYPE")) throw IOException("Unexpected content")
        val root = try {
            DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }.newDocumentBuilder().parse(ByteArrayInputStream(xml))
        } catch (e: SAXException) {
            throw IOException(e)
        }
        val tables = root.getElementsByTagNameNS("*", "tbl")
        return (0 until tables.length).map { t ->
            children(tables.item(t), "tr").map { row -> children(row, "tc").map(::text) }
        }
    }

    private fun document(input: InputStream): ByteArray = ZipInputStream(input).use { zip ->
        generateSequence { zip.nextEntry }.firstOrNull { it.name == "word/document.xml" } ?: throw IOException("Not a Word file")
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(16_384)
        while (true) {
            val n = zip.read(buffer)
            if (n < 0) break
            out.write(buffer, 0, n)
            if (out.size() > LIMIT) throw IOException("The file is too large")
        }
        out.toByteArray()
    }

    private fun children(node: Node, name: String): List<Element> =
        (0 until node.childNodes.length).map { node.childNodes.item(it) }.filterIsInstance<Element>().filter { it.localName == name }

    /** Two spaces between paragraphs, so two phone numbers in one cell stay apart. */
    private fun text(cell: Element): String = children(cell, "p").joinToString("  ") { p -> buildString { collect(p, this) } }

    private fun collect(node: Node, out: StringBuilder) {
        for (i in 0 until node.childNodes.length) {
            val child = node.childNodes.item(i) as? Element ?: continue
            when (child.localName) {
                "t" -> out.append(child.textContent)
                "tab", "br" -> out.append("  ")
                else -> collect(child, out)
            }
        }
    }
}
