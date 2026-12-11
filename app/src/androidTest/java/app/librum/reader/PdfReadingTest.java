package app.librum.reader;

import static org.junit.Assert.*;

import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.pdf.PdfDocument;

import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.file.Files;

/** Uses Android's actual PDF engine; Robolectric does not implement its native document calls. */
public class PdfReadingTest {
    @Test
    public void extractsCoverAndRendersSelectedPage() throws Exception {
        File cache = InstrumentationRegistry.getInstrumentation().getTargetContext().getCacheDir();
        File folder = Files.createTempDirectory(cache.toPath(), "pdf-test-").toFile();
        try {
            File file = new File(folder, "source");
            PdfDocument doc = new PdfDocument();
            try (FileOutputStream out = new FileOutputStream(file)) {
                for (int i = 0; i < 2; i++) {
                    PdfDocument.Page page =
                            doc.startPage(
                                    new PdfDocument.PageInfo.Builder(180, 240, i + 1).create());
                    page.getCanvas().drawColor(i == 0 ? Color.RED : Color.BLUE);
                    doc.finishPage(page);
                }
                doc.writeTo(out);
            } finally {
                doc.close();
            }
            Edition edition = BookFiles.pdf(file, folder, "Colors");
            assertEquals(2, edition.pdfPages);
            assertTrue(new File(folder, edition.cover).isFile());
            Bitmap bitmap = BookFiles.pdfPage(file, 1, 180);
            assertEquals(240, bitmap.getHeight());
            assertEquals(Color.BLUE, bitmap.getPixel(90, 120));
            bitmap.recycle();
        } finally {
            BookFiles.discard(folder);
        }
    }
}
