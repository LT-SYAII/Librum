package app.librum.reader;

import static org.junit.Assert.*;

import android.content.Context;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class LibraryTest {
    private Context context;
    private Library library;

    @Before
    public void open() {
        context = RuntimeEnvironment.getApplication();
        library = new Library(context);
    }

    @After
    public void close() {
        library.close();
    }

    @Test
    public void importsOnceAndRestoresShelfProgressBookmarksAndNotes() throws Exception {
        byte[] text =
                "# Departure\nBlue water.\n# Return\nRed sails.".getBytes(StandardCharsets.UTF_8);
        assertEquals(3, library.books().size());
        BookFiles.importStream(
                library, "My story.txt", "text/plain", new ByteArrayInputStream(text));
        assertTrue(
                BookFiles.importStream(
                                library,
                                "Other name.txt",
                                "text/plain",
                                new ByteArrayInputStream(text))
                        .contains("already"));
        assertEquals(4, library.books().size());
        String id = library.books().get(0).id;
        library.createShelf("Rail journeys");
        library.move(id, "Rail journeys");
        library.opened(id);
        library.position(id, 1, 4, 70);
        library.mark(id, 1, 4, 4, "sails", null);
        library.mark(id, 1, 0, 3, "Red", "Paint color");
        library.mark(id, 1, 0, 3, "Red", null);
        library.close();
        library = new Library(context);
        Book book = library.book(id);
        assertEquals("Rail journeys", book.shelf);
        assertEquals(Book.READING, book.status);
        assertEquals(1, book.section);
        assertEquals(4, book.anchor);
        assertEquals(70, book.percent);
        assertEquals("Red sails.", library.chapter(id, 1).text);
        assertEquals(2, library.marks(id, 1).size());
        assertEquals("Paint color", library.marks(id, 1).get(0).note);
        library.status(id, Book.UNREAD);
        assertEquals(0, library.book(id).anchor);
        library.remove(id);
        assertNull(library.book(id));
        assertTrue(library.marks(null, null).isEmpty());
        assertFalse(library.directory(id).exists());
    }

    @Test
    public void interruptedOrInvalidImportLeavesNoLibraryEntry() {
        assertThrows(
                IOException.class,
                () ->
                        BookFiles.importStream(
                                library,
                                "Broken.epub",
                                "application/epub+zip",
                                new ByteArrayInputStream(new byte[] {1, 2, 3})));
        assertEquals(3, library.books().size());
        assertEquals(0, library.directory("").list().length);
    }

    @Test
    public void splitsForegroundTimeAtLocalMidnight() {
        LocalDate today = LocalDate.of(2025, 10, 26);
        long midnight = today.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
        library.recordTime("tide", 90000, midnight + 30000);
        assertEquals(Long.valueOf(60000), library.dailyTotals().get(today.minusDays(1).toString()));
        assertEquals(Long.valueOf(30000), library.dailyTotals().get(today.toString()));
        assertEquals(Long.valueOf(90000), library.bookTotals().get("tide"));
        library.remove("tide");
        assertTrue(library.bookTotals().isEmpty());
    }
}
