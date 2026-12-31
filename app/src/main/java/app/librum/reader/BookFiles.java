package app.librum.reader;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.pdf.PdfRenderer;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Locale;
import java.util.UUID;

public final class BookFiles {
    private static final int MIB = 1024 * 1024;

    public static String importUri(Context context, Uri uri) throws IOException {
        ContentResolver resolver = context.getContentResolver();
        String name = "Book";
        try (Cursor cursor =
                resolver.query(
                        uri, new String[] {OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst() && !cursor.isNull(0))
                name = cursor.getString(0);
        }
        try (InputStream in = resolver.openInputStream(uri)) {
            if (in == null)
                throw new IOException("The document provider could not open this book.");
            return importStream(Library.get(context), name, resolver.getType(uri), in);
        } catch (IOException e) {
            throw new IOException("“" + name + "”: " + e.getMessage(), e);
        }
    }

    static String importStream(Library library, String name, String mime, InputStream in)
            throws IOException {
        File stage = library.directory(".import-" + UUID.randomUUID());
        if (!stage.mkdirs()) throw new IOException("Cannot create space for this book.");
        try {
            File source = new File(stage, "source");
            MessageDigest digest;
            try {
                digest = MessageDigest.getInstance("SHA-256");
            } catch (NoSuchAlgorithmException e) {
                throw new AssertionError(e);
            }
            try (OutputStream out = new FileOutputStream(source)) {
                byte[] buffer = new byte[32768];
                long size = 0;
                for (int n; (n = in.read(buffer)) != -1; ) {
                    if ((size += n) > 128L * MIB)
                        throw new IOException("The import limit is 128 MB per book.");
                    out.write(buffer, 0, n);
                    digest.update(buffer, 0, n);
                }
            }
            StringBuilder hash = new StringBuilder();
            for (byte b : digest.digest()) hash.append(String.format(Locale.ROOT, "%02x", b & 255));
            String id = hash.toString();
            Book existing = library.book(id);
            if (existing != null) return existing.title + " is already in your library.";
            String format = format(name, mime, source);
            String title = name.replaceFirst("(?i)\\.(txt|epub|pdf)$", "").trim();
            if (title.isEmpty()) title = "Untitled book";
            Edition edition;
            if (format.equals("PDF")) {
                edition = pdf(source, stage, title);
            } else if (format.equals("EPUB")) {
                edition = EpubEdition.read(source, stage, title);
            } else {
                try (InputStream text = new FileInputStream(source)) {
                    edition = TextEdition.read(bytes(text, 8 * MIB), title);
                }
            }
            if (!format.equals("PDF") && !source.delete())
                throw new IOException("Cannot finish unpacking the book.");
            synchronized (BookFiles.class) {
                existing = library.book(id);
                if (existing != null) return existing.title + " is already in your library.";
                File destination = library.directory(id);
                if (destination.exists())
                    discard(destination); // interrupted before the database commit
                if (!stage.renameTo(destination))
                    throw new IOException("Could not save this book to device storage.");
                try {
                    library.add(id, edition, format);
                } catch (RuntimeException e) {
                    discard(destination);
                    throw e;
                }
            }
            return "Added “" + edition.title + "”.";
        } finally {
            discard(stage);
        }
    }

    private static String format(String name, String mime, File file) throws IOException {
        String lower = name.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".txt")) return "TXT";
        if (lower.endsWith(".epub")) return "EPUB";
        if (lower.endsWith(".pdf")) return "PDF";
        if ("application/epub+zip".equals(mime)) return "EPUB";
        if ("application/pdf".equals(mime)) return "PDF";
        if ("text/plain".equals(mime)) return "TXT";
        if (file.length() >= 5) {
            try (DataInputStream header = new DataInputStream(new FileInputStream(file))) {
                int magic = header.readInt();
                if (magic == 0x504b0304) return "EPUB";
                if (magic == 0x25504446 && header.readByte() == '-') return "PDF";
            }
        }
        throw new IOException("Choose an EPUB, PDF, or TXT file.");
    }

    static Edition pdf(File source, File directory, String title) throws IOException {
        Edition edition = new Edition(title);
        try (ParcelFileDescriptor fd =
                        ParcelFileDescriptor.open(source, ParcelFileDescriptor.MODE_READ_ONLY);
                PdfRenderer pdf = new PdfRenderer(fd)) {
            edition.pdfPages = pdf.getPageCount();
            if (edition.pdfPages == 0) throw new IOException("This PDF has no pages.");
            Bitmap cover = render(pdf, 0, 320);
            try (OutputStream out = new FileOutputStream(new File(directory, "cover.png"))) {
                if (!cover.compress(Bitmap.CompressFormat.PNG, 100, out))
                    throw new IOException("Cannot store PDF cover.");
            } finally {
                cover.recycle();
            }
            edition.cover = "cover.png";
        } catch (SecurityException e) {
            throw new IOException("This PDF needs a password. Import an unlocked copy.", e);
        }
        return edition;
    }

    public static Bitmap pdfPage(File file, int index, int width) throws IOException {
        try (ParcelFileDescriptor fd =
                        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
                PdfRenderer pdf = new PdfRenderer(fd)) {
            return render(pdf, index, width);
        }
    }

    private static Bitmap render(PdfRenderer renderer, int index, int width) {
        try (PdfRenderer.Page page = renderer.openPage(index)) {
            double ratio = (double) page.getHeight() / page.getWidth();
            int w = Math.max(1, Math.min(width, Math.min(2048, (int) Math.sqrt(3000000 / ratio))));
            int h = Math.max(1, Math.min(8192, (int) Math.round(w * ratio)));
            Bitmap bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            bitmap.eraseColor(Color.WHITE);
            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
            return bitmap;
        }
    }

    public static Bitmap image(File file, int maxEdge) {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(file.getPath(), options);
        if (options.outWidth <= 0 || options.outHeight <= 0) return null;
        int longest = Math.max(options.outWidth, options.outHeight);
        options.inSampleSize = 1;
        while (longest / options.inSampleSize > maxEdge) options.inSampleSize *= 2;
        options.inJustDecodeBounds = false;
        return BitmapFactory.decodeFile(file.getPath(), options);
    }

    public static byte[] bytes(InputStream in, int limit) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        for (int n; (n = in.read(buffer)) != -1; ) {
            if (out.size() + n > limit)
                throw new IOException("Text files must be 8 MB or smaller.");
            out.write(buffer, 0, n);
        }
        return out.toByteArray();
    }

    static void discard(File file) {
        File[] files = file.listFiles();
        if (files != null) for (File child : files) discard(child);
        if (file.exists() && !file.delete())
            Log.w("Librum", "Could not clean up " + file.getName());
    }
}
