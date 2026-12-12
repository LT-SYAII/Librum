package app.librum.reader;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The common reading order produced by the text and EPUB importers. */
public final class Edition {
    String title, author = "Unknown author", cover = "";
    final List<Chapter> chapters = new ArrayList<>();
    int pdfPages;
    private int indexedCharacters;

    Edition(String title) {
        this.title = title;
    }

    void addChapter(Chapter chapter) throws IOException {
        indexedCharacters += chapter.text.length();
        if (indexedCharacters > 10000000 || chapters.size() >= 4096) {
            throw new IOException("This book is too large to index on this device.");
        }
        if (chapter.text.length() <= 40000) {
            chapters.add(chapter);
            return;
        }
        int start = 0, piece = 0;
        while (start < chapter.text.length()) {
            int end = Math.min(start + 40000, chapter.text.length());
            if (end < chapter.text.length()) {
                int space = chapter.text.lastIndexOf(' ', end);
                if (space > end - 1500) end = space + 1;
                else if (Character.isLowSurrogate(chapter.text.charAt(end))) end--;
            }
            Map<Integer, String> pictures = new LinkedHashMap<>();
            for (Map.Entry<Integer, String> p : chapter.pictures.entrySet()) {
                if (p.getKey() >= start && p.getKey() < end)
                    pictures.put(p.getKey() - start, p.getValue());
            }
            String label = ++piece == 1 ? chapter.title : chapter.title + " (continued)";
            chapters.add(new Chapter(label, chapter.text.substring(start, end), pictures));
            if (chapters.size() > 4096)
                throw new IOException("This book has more than 4,096 sections.");
            start = end;
        }
    }

    public static final class Chapter {
        public final String title, text;
        public final Map<Integer, String> pictures;

        Chapter(String title, String text) {
            this(title, text, new LinkedHashMap<>());
        }

        Chapter(String title, String text, Map<Integer, String> pictures) {
            this.title = title;
            this.text = text;
            this.pictures = pictures;
        }
    }
}
