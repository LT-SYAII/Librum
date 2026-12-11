package app.librum.reader;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.nodes.Node;
import org.jsoup.nodes.TextNode;
import org.jsoup.parser.Parser;
import org.jsoup.select.NodeTraversor;
import org.jsoup.select.NodeVisitor;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipException;
import java.util.zip.ZipFile;

/** Reads the package's spine; ZIP member names are never used as filesystem paths. */
final class EpubEdition {
    private static final int MIB = 1024 * 1024;
    private final ZipFile zip;
    private final File directory;
    private final Map<String, String> images = new HashMap<>();
    private int expanded;

    private EpubEdition(ZipFile zip, File directory) {
        this.zip = zip;
        this.directory = directory;
    }

    static Edition read(File source, File directory, String fallback) throws IOException {
        try (ZipFile zip = new ZipFile(source)) {
            return new EpubEdition(zip, directory).unpack(fallback);
        } catch (ZipException e) {
            throw new IOException("This EPUB archive is damaged or incomplete.", e);
        }
    }

    private Edition unpack(String fallback) throws IOException {
        Element root = xml("META-INF/container.xml").selectFirst("rootfile[full-path]");
        if (root == null) throw new IOException("This EPUB has no package document.");
        String packagePath = resolve("", root.attr("full-path"));
        Document opf = xml(packagePath);
        Edition edition = new Edition(fallback);
        Element metadata = opf.selectFirst("metadata");
        if (metadata != null) {
            edition.title = metadata(metadata, "title", fallback);
            edition.author = metadata(metadata, "creator", edition.author);
        }
        Map<String, String> items = new HashMap<>();
        Map<String, String> labels = new LinkedHashMap<>();
        Element legacyCover = opf.selectFirst("meta[name=cover]");
        String coverId = legacyCover == null ? "" : legacyCover.attr("content");
        for (Element item : opf.select("manifest > item")) {
            String path = resolve(packagePath, item.attr("href"));
            if (path == null) continue;
            items.put(item.id(), path);
            String properties = " " + item.attr("properties").trim().replaceAll("\\s+", " ") + " ";
            if (properties.contains(" cover-image ") || item.id().equals(coverId))
                edition.cover = image(path);
            if (properties.contains(" nav ") && zip.getEntry(path) != null) {
                Document nav = html(path);
                Element toc = nav.selectFirst("nav");
                for (Element candidate : nav.select("nav")) {
                    if (java.util.Arrays.asList(candidate.attr("epub:type").split("\\s+"))
                            .contains("toc")) {
                        toc = candidate;
                        break;
                    }
                }
                if (toc != null)
                    for (Element link : toc.select("a[href]")) {
                        labels.putIfAbsent(resolve(path, link.attr("href")), link.text());
                    }
            }
        }
        Element spine = opf.selectFirst("spine");
        if (spine == null) throw new IOException("This EPUB has no reading order.");
        Set<String> encrypted = new HashSet<>();
        if (zip.getEntry("META-INF/encryption.xml") != null) {
            for (Element cipher : xml("META-INF/encryption.xml").getAllElements()) {
                String tag = cipher.tagName();
                if (tag.equals("CipherReference") || tag.endsWith(":CipherReference")) {
                    encrypted.add(resolve("", cipher.attr("URI")));
                }
            }
        }
        String ncx = items.get(spine.attr("toc"));
        if (ncx != null && zip.getEntry(ncx) != null)
            for (Element item : xml(ncx).select("navPoint")) {
                Element src = item.selectFirst("content[src]"),
                        label = item.selectFirst("navLabel");
                if (src != null && label != null)
                    labels.putIfAbsent(resolve(ncx, src.attr("src")), label.text());
            }
        for (Element ref : spine.select("itemref")) {
            String path = items.get(ref.attr("idref"));
            if (path == null || zip.getEntry(path) == null)
                throw new IOException("An EPUB chapter is missing.");
            if (encrypted.contains(path))
                throw new IOException("The chapters are encrypted. Choose a DRM-free EPUB.");
            Document doc = html(path);
            Element body = doc.body();
            String title = labels.get(path);
            Element heading = body.selectFirst("h1,h2,h3");
            if (title == null || title.trim().isEmpty())
                title = heading == null ? doc.title() : heading.text();
            if (title.isEmpty()) title = "Chapter " + (edition.chapters.size() + 1);
            if (heading != null && title.equals(heading.text())) heading.remove();
            body.select("script,style,nav,iframe,object,[hidden]").remove();
            Edition.Chapter chapter = chapter(path, title, body);
            if (!chapter.text.isEmpty()) edition.addChapter(chapter);
            else if (heading != null && !heading.text().isEmpty())
                edition.addChapter(new Edition.Chapter(title, heading.text()));
        }
        if (edition.chapters.isEmpty())
            throw new IOException("No readable chapters were found in this EPUB.");
        return edition;
    }

    private Edition.Chapter chapter(String path, String title, Element body) throws IOException {
        Map<Integer, String> pictures = new LinkedHashMap<>();
        for (Element img : body.select("img,image")) {
            String src =
                    img.hasAttr("src")
                            ? img.attr("src")
                            : img.hasAttr("href") ? img.attr("href") : img.attr("xlink:href");
            String local = image(resolve(path, src));
            if (local.isEmpty()) img.replaceWith(new TextNode(img.attr("alt")));
            else img.attr("data-librum-image", local);
        }
        StringBuilder text = new StringBuilder();
        NodeTraversor.traverse(
                new NodeVisitor() {
                    public void head(Node n, int depth) {
                        if (n instanceof TextNode) {
                            String value = ((TextNode) n).text();
                            for (int i = 0; i < value.length(); i++) {
                                char c = value.charAt(i);
                                if (!Character.isWhitespace(c)) text.append(c);
                                else if (text.length() > 0
                                        && !Character.isWhitespace(text.charAt(text.length() - 1)))
                                    text.append(' ');
                            }
                        } else if (n instanceof Element) {
                            Element el = (Element) n;
                            if (el.isBlock() || el.normalName().equals("br")) lineBreak(text);
                            if ((el.normalName().equals("img") || el.normalName().equals("image"))
                                    && el.hasAttr("data-librum-image")) {
                                lineBreak(text);
                                pictures.put(text.length(), el.attr("data-librum-image"));
                                text.append('\ufffc');
                                lineBreak(text);
                            }
                        }
                    }

                    public void tail(Node n, int depth) {
                        if (n instanceof Element && ((Element) n).isBlock()) lineBreak(text);
                    }
                },
                body);
        return new Edition.Chapter(title, text.toString().trim(), pictures);
    }

    private static void lineBreak(StringBuilder b) {
        int n = b.length();
        if (n > 0 && b.charAt(n - 1) == ' ') b.setLength(--n);
        if (n > 0 && b.charAt(n - 1) != '\n') b.append("\n\n");
    }

    private static String metadata(Element meta, String name, String fallback) {
        for (Element e : meta.children()) {
            String tag = e.tagName().toLowerCase(Locale.ROOT);
            if ((tag.equals(name) || tag.endsWith(":" + name)) && !e.text().isEmpty())
                return e.text();
        }
        return fallback;
    }

    static String resolve(String base, String href) {
        if (href.isEmpty() || href.indexOf('\\') >= 0) return null;
        try {
            URI ref = new URI(href.replace(" ", "%20"));
            if (ref.isAbsolute() || ref.getAuthority() != null) return null;
            String path = ref.getPath();
            if (path.isEmpty()) return base;
            String parent = base.substring(0, base.lastIndexOf('/') + 1);
            URI normalized =
                    new URI(null, null, path.startsWith("/") ? path : "/" + parent + path, null)
                            .normalize();
            String result = normalized.getPath().substring(1);
            return result.startsWith("../") || result.equals("..") ? null : result;
        } catch (URISyntaxException e) {
            return null;
        }
    }

    private Document xml(String path) throws IOException {
        return document(path, Parser.xmlParser());
    }

    private Document html(String path) throws IOException {
        return document(path, Parser.htmlParser());
    }

    private Document document(String path, Parser parser) throws IOException {
        ByteArrayOutputStream data = new ByteArrayOutputStream();
        extract(path, data, 4 * MIB);
        return Jsoup.parse(new java.io.ByteArrayInputStream(data.toByteArray()), null, "", parser);
    }

    private String image(String path) throws IOException {
        if (path == null || zip.getEntry(path) == null) return "";
        if (images.containsKey(path)) return images.get(path);
        String name = "image-" + images.size();
        try (OutputStream out = new FileOutputStream(new File(directory, name))) {
            extract(path, out, 16 * MIB);
        }
        images.put(path, name);
        return name;
    }

    private void extract(String path, OutputStream out, int limit) throws IOException {
        ZipEntry entry = path == null ? null : zip.getEntry(path);
        if (entry == null) throw new IOException("A required EPUB file is missing: " + path);
        int size = 0;
        try (InputStream in = zip.getInputStream(entry)) {
            byte[] buffer = new byte[16384];
            for (int n; (n = in.read(buffer)) != -1; ) {
                size += n;
                expanded += n;
                if (size > limit || expanded > 96 * MIB)
                    throw new IOException("This EPUB exceeds the on-device import limit.");
                out.write(buffer, 0, n);
            }
        }
    }
}
