package app.librum.reader;

import static org.junit.Assert.*;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public class EditionTest {
    @Rule public TemporaryFolder temp = new TemporaryFolder();

    @Test
    public void parsesUnicodeTextAndChapterHeadings() throws Exception {
        String source = "Chapter I: Arrival\r\n\r\nA paper bird.\r\n\r\n# 夜明け\r\n朝が来た。";
        Edition e = TextEdition.read(source.getBytes(StandardCharsets.UTF_16), "Story");
        assertEquals(2, e.chapters.size());
        assertEquals("Chapter I: Arrival", e.chapters.get(0).title);
        assertEquals("A paper bird.", e.chapters.get(0).text);
        assertEquals("朝が来た。", e.chapters.get(1).text);
    }

    @Test
    public void rejectsEmptyAndBinaryText() {
        assertThrows(IOException.class, () -> TextEdition.read(new byte[] {' ', '\n'}, "Empty"));
        assertThrows(IOException.class, () -> TextEdition.read(new byte[] {0, 'f'}, "Binary"));
    }

    @Test
    public void longLinesAreSplitWithoutLosingCharactersOrSurrogates() throws Exception {
        String source = "a".repeat(39999) + "🌙" + "b".repeat(42000);
        Edition e = TextEdition.read(source.getBytes(StandardCharsets.UTF_8), "Scroll");
        StringBuilder joined = new StringBuilder();
        for (Edition.Chapter c : e.chapters) {
            assertTrue(c.text.length() <= 40001);
            assertFalse(Character.isHighSurrogate(c.text.charAt(c.text.length() - 1)));
            joined.append(c.text);
        }
        assertEquals(source, joined.toString());
    }

    @Test
    public void epubUsesSpineOrderTocAndLocalIllustrations() throws Exception {
        Map<String, String> entries = packageFiles();
        entries.put(
                "OPS/nav.xhtml",
                "<nav epub:type='landmarks'><a href='x.xhtml'>Wrong</a></nav><nav"
                        + " epub:type='toc'><a href='part/title%20page.xhtml#first'>At sea</a><a"
                        + " href='x.xhtml'>At home</a></nav>");
        entries.put(
                "OPS/part/title page.xhtml",
                "<body><h1>At sea</h1><p>One <i>blue</i> boat.</p><img src='../art/one.png'><p>Two"
                        + " sails.</p><script>do not display</script></body>");
        entries.put("OPS/x.xhtml", "<p>The end.</p>");
        entries.put("OPS/art/one.png", "fixture-image-bytes");
        File directory = temp.newFolder();
        Edition e = EpubEdition.read(zip(entries), directory, "Filename");
        assertEquals("The boat", e.title);
        assertEquals("Ada", e.author);
        assertEquals(2, e.chapters.size());
        assertEquals("At sea", e.chapters.get(0).title);
        assertEquals("At home", e.chapters.get(1).title);
        assertEquals("One blue boat.\n\n\ufffc\n\nTwo sails.", e.chapters.get(0).text);
        int at = e.chapters.get(0).text.indexOf('\ufffc');
        assertEquals(e.cover, e.chapters.get(0).pictures.get(at));
        assertArrayEquals(
                "fixture-image-bytes".getBytes(StandardCharsets.UTF_8),
                Files.readAllBytes(new File(directory, e.cover).toPath()));
    }

    @Test
    public void readsEpub2ContentsFromNcx() throws Exception {
        Map<String, String> entries = packageFiles();
        entries.put(
                "OPS/main.opf",
                entries.get("OPS/main.opf")
                        .replace("<spine>", "<spine toc='ncx'>")
                        .replace("</manifest>", "<item id='ncx' href='toc.ncx'/></manifest>"));
        entries.put(
                "OPS/toc.ncx",
                "<ncx><navMap><navPoint><navLabel><text>Crossing</text></navLabel>"
                        + "<content src='part/title%20page.xhtml'/></navPoint></navMap></ncx>");
        entries.put("OPS/part/title page.xhtml", "<p>The ferry left.</p>");
        entries.put("OPS/x.xhtml", "<p>The ferry arrived.</p>");
        Edition book = EpubEdition.read(zip(entries), temp.newFolder(), "Boat");
        assertEquals("Crossing", book.chapters.get(0).title);
        assertEquals("The ferry arrived.", book.chapters.get(1).text);
    }

    @Test
    public void reportsEncryptedChapters() throws Exception {
        Map<String, String> entries = packageFiles();
        entries.put(
                "META-INF/encryption.xml",
                "<encryption><enc:CipherReference"
                    + " URI='OPS/part/title%20page.xhtml'/></encryption>");
        entries.put("OPS/part/title page.xhtml", "encrypted bytes");
        IOException error =
                assertThrows(
                        IOException.class,
                        () -> EpubEdition.read(zip(entries), temp.newFolder(), "Boat"));
        assertTrue(error.getMessage().contains("encrypted"));
    }

    @Test
    public void missingSpineChapterFailsTheImport() throws Exception {
        assertThrows(
                IOException.class,
                () -> EpubEdition.read(zip(packageFiles()), temp.newFolder(), "Missing"));
    }

    @Test
    public void resolvesInternalPathsAndRejectsExternalImages() {
        assertEquals(
                "OPS/art/1+2.png", EpubEdition.resolve("OPS/text/a.xhtml", "../art/1+2.png#view"));
        assertNull(EpubEdition.resolve("OPS/text/a.xhtml", "https://example.org/reference.png"));
        assertNull(EpubEdition.resolve("OPS/text/a.xhtml", "../../../outside"));
    }

    private Map<String, String> packageFiles() {
        Map<String, String> entries = new LinkedHashMap<>();
        entries.put(
                "META-INF/container.xml",
                "<container><rootfiles><rootfile"
                        + " full-path='OPS/main.opf'/></rootfiles></container>");
        entries.put(
                "OPS/main.opf",
                "<package><metadata><dc:title>The"
                    + " boat</dc:title><dc:creator>Ada</dc:creator></metadata><manifest><item"
                    + " id='x' href='x.xhtml'/><item id='t' href='part/title%20page.xhtml'/><item"
                    + " id='nav' properties='nav' href='nav.xhtml'/><item id='cover'"
                    + " properties='cover-image' href='art/one.png'/></manifest><spine><itemref"
                    + " idref='t'/><itemref idref='x'/></spine></package>");
        return entries;
    }

    private File zip(Map<String, String> entries) throws Exception {
        File file = temp.newFile();
        try (ZipOutputStream out = new ZipOutputStream(new FileOutputStream(file))) {
            for (Map.Entry<String, String> entry : entries.entrySet()) {
                out.putNextEntry(new ZipEntry(entry.getKey()));
                out.write(entry.getValue().getBytes(StandardCharsets.UTF_8));
                out.closeEntry();
            }
        }
        return file;
    }
}
