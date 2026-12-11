package app.librum.reader;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.StringReader;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class TextEdition {
    private static final Pattern HEADING =
            Pattern.compile(
                    "^(?:#{1,3}\\s+(.{1,140})|((?:chapter|part|book|bab)\\s+"
                            + "(?:\\d+|[ivxlcdm]+|one|two|three|four|five|six|seven|eight|nine|ten)"
                            + "(?:\\s*[:.\\-–—]\\s*.{0,110})?|prologue|epilogue))$",
                    Pattern.CASE_INSENSITIVE);

    static Edition read(byte[] bytes, String title) throws IOException {
        Charset charset = StandardCharsets.UTF_8;
        int skip = 0;
        if (bytes.length >= 2 && bytes[0] == -1 && bytes[1] == -2) {
            charset = StandardCharsets.UTF_16LE;
            skip = 2;
        } else if (bytes.length >= 2 && bytes[0] == -2 && bytes[1] == -1) {
            charset = StandardCharsets.UTF_16BE;
            skip = 2;
        }
        String text;
        try {
            text =
                    charset.newDecoder()
                            .decode(ByteBuffer.wrap(bytes, skip, bytes.length - skip))
                            .toString();
        } catch (CharacterCodingException e) {
            throw new IOException("Save the text as UTF-8 or UTF-16, then import it again.", e);
        }
        if (text.indexOf('\0') >= 0)
            throw new IOException("This file does not contain plain text.");
        if (text.startsWith("\ufeff")) text = text.substring(1);

        Edition edition = new Edition(title);
        String heading = "Opening";
        StringBuilder body = new StringBuilder();
        BufferedReader lines = new BufferedReader(new StringReader(text));
        for (String line; (line = lines.readLine()) != null; ) {
            Matcher match = HEADING.matcher(line.trim());
            if (match.matches()) {
                add(edition, heading, body);
                heading = match.group(1) != null ? match.group(1) : match.group(2);
            } else {
                body.append(line).append('\n');
                if (body.length() > 36000) add(edition, heading, body);
            }
        }
        add(edition, heading, body);
        if (edition.chapters.isEmpty())
            throw new IOException("No readable text was found in this file.");
        return edition;
    }

    private static void add(Edition edition, String title, StringBuilder body) throws IOException {
        String text = body.toString().trim();
        body.setLength(0);
        if (!text.isEmpty()) {
            String label =
                    title.equals("Opening") && !edition.chapters.isEmpty()
                            ? "Section " + (edition.chapters.size() + 1)
                            : title;
            edition.addChapter(new Edition.Chapter(label, text));
        }
    }
}
