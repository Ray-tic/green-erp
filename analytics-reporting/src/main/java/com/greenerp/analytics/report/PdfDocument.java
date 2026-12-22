package com.greenerp.analytics.report;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

// Rédacteur PDF minimal (texte et tableaux, polices Helvetica standard) pour éviter une dépendance externe.
// Les textes sont encodés en WinAnsi : tout caractère hors de ce jeu est remplacé par un équivalent ASCII.
public final class PdfDocument {

    private static final Charset WIN_ANSI = Charset.forName("windows-1252");
    private static final float PAGE_WIDTH = 595;
    private static final float PAGE_HEIGHT = 842;
    private static final float MARGIN = 40;
    private static final float FOOTER_HEIGHT = 28;
    private static final float BODY_SIZE = 9;
    private static final float LEADING = 12.5f;
    private static final float CELL_PADDING = 3;
    // Largeur moyenne d'un caractère Helvetica, majorée pour ne jamais déborder d'une colonne.
    private static final float CHAR_WIDTH_RATIO = 0.55f;

    private final String footerLabel;
    private final List<StringBuilder> pages = new ArrayList<>();
    private float y;
    private Image image;

    private record Image(byte[] jpeg, int pixelWidth, int pixelHeight) {
    }

    public PdfDocument(String footerLabel) {
        this.footerLabel = footerLabel;
        newPage();
    }

    // Une seule image par document ; le JPEG est intégré tel quel (filtre DCTDecode).
    public void image(byte[] jpeg, int pixelWidth, int pixelHeight, float height) {
        ensureSpace(height + 10);
        image = new Image(jpeg, pixelWidth, pixelHeight);
        float width = height * pixelWidth / pixelHeight;
        y -= height;
        pageContent().append("q ").append(width).append(" 0 0 ").append(height).append(' ')
                .append(MARGIN).append(' ').append(y).append(" cm /Logo Do Q\n");
        y -= 10;
    }

    public void title(String text) {
        ensureSpace(30);
        line(text, 18, true, MARGIN);
        y -= 8;
    }

    public void heading(String text) {
        ensureSpace(40);
        y -= 8;
        line(text, 13, true, MARGIN);
        y -= 2;
    }

    public void paragraph(String text) {
        for (String wrapped : wrap(text, usableWidth(), BODY_SIZE)) {
            ensureSpace(LEADING);
            line(wrapped, BODY_SIZE, false, MARGIN);
        }
    }

    public void spacer(float height) {
        y -= height;
    }

    public void table(float[] columnWidths, String[] headers, List<String[]> rows) {
        drawRow(columnWidths, headers, true, headers);
        for (String[] row : rows) {
            drawRow(columnWidths, row, false, headers);
        }
    }

    public byte[] toBytes() {
        List<byte[]> contents = new ArrayList<>();
        for (int index = 0; index < pages.size(); index++) {
            StringBuilder page = new StringBuilder(pages.get(index));
            String footer = sanitize(footerLabel) + "   -   Page " + (index + 1) + " / " + pages.size();
            appendText(page, footer, 8, false, MARGIN, MARGIN - 10);
            contents.add(page.toString().getBytes(WIN_ANSI));
        }
        try {
            return assemble(contents);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private byte[] assemble(List<byte[]> contents) throws IOException {
        int pageCount = contents.size();
        List<Integer> offsets = new ArrayList<>();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write("%PDF-1.4\n%\u00e2\u00e3\u00cf\u00d3\n".getBytes(Charset.forName("ISO-8859-1")));

        StringBuilder kids = new StringBuilder();
        for (int index = 0; index < pageCount; index++) {
            kids.append(5 + 2 * index).append(" 0 R ");
        }
        writeObject(out, offsets, "<< /Type /Catalog /Pages 2 0 R >>");
        writeObject(out, offsets, "<< /Type /Pages /Kids [" + kids.toString().trim() + "] /Count " + pageCount + " >>");
        writeObject(out, offsets, "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>");
        writeObject(out, offsets, "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold /Encoding /WinAnsiEncoding >>");
        String images = image == null ? "" : " /XObject << /Logo " + (5 + 2 * pageCount) + " 0 R >>";
        for (int index = 0; index < pageCount; index++) {
            int contentObject = 6 + 2 * index;
            writeObject(out, offsets, "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 " + (int) PAGE_WIDTH + " " + (int) PAGE_HEIGHT
                    + "] /Resources << /Font << /F1 3 0 R /F2 4 0 R >>" + images + " >> /Contents " + contentObject + " 0 R >>");
            byte[] content = contents.get(index);
            offsets.add(out.size());
            out.write(((offsets.size()) + " 0 obj\n<< /Length " + content.length + " >>\nstream\n").getBytes(WIN_ANSI));
            out.write(content);
            out.write("\nendstream\nendobj\n".getBytes(WIN_ANSI));
        }

        if (image != null) {
            offsets.add(out.size());
            out.write((offsets.size() + " 0 obj\n<< /Type /XObject /Subtype /Image /Width " + image.pixelWidth()
                    + " /Height " + image.pixelHeight() + " /ColorSpace /DeviceRGB /BitsPerComponent 8 /Filter /DCTDecode"
                    + " /Length " + image.jpeg().length + " >>\nstream\n").getBytes(WIN_ANSI));
            out.write(image.jpeg());
            out.write("\nendstream\nendobj\n".getBytes(WIN_ANSI));
        }

        int xrefOffset = out.size();
        StringBuilder xref = new StringBuilder("xref\n0 " + (offsets.size() + 1) + "\n0000000000 65535 f \n");
        for (int offset : offsets) {
            xref.append(String.format(Locale.ROOT, "%010d 00000 n \n", offset));
        }
        xref.append("trailer\n<< /Size ").append(offsets.size() + 1).append(" /Root 1 0 R >>\nstartxref\n")
                .append(xrefOffset).append("\n%%EOF\n");
        out.write(xref.toString().getBytes(WIN_ANSI));
        return out.toByteArray();
    }

    private static void writeObject(ByteArrayOutputStream out, List<Integer> offsets, String body) throws IOException {
        offsets.add(out.size());
        out.write((offsets.size() + " 0 obj\n" + body + "\nendobj\n").getBytes(WIN_ANSI));
    }

    private void drawRow(float[] widths, String[] cells, boolean header, String[] headers) {
        List<List<String>> wrapped = new ArrayList<>();
        int lines = 1;
        for (int column = 0; column < widths.length; column++) {
            String cell = column < cells.length && cells[column] != null ? cells[column] : "";
            List<String> cellLines = wrap(cell, widths[column] - 2 * CELL_PADDING, BODY_SIZE);
            wrapped.add(cellLines);
            lines = Math.max(lines, cellLines.size());
        }
        float rowHeight = lines * LEADING + 2 * CELL_PADDING;
        if (y - rowHeight < MARGIN + FOOTER_HEIGHT) {
            newPage();
            if (!header) {
                drawRow(widths, headers, true, headers);
            }
        }
        float top = y;
        if (header) {
            pageContent().append("0.90 0.93 0.91 rg ").append(MARGIN).append(' ').append(top - rowHeight).append(' ')
                    .append(sum(widths)).append(' ').append(rowHeight).append(" re f 0 g\n");
        }
        float x = MARGIN;
        for (int column = 0; column < widths.length; column++) {
            float textY = top - CELL_PADDING - BODY_SIZE;
            for (String cellLine : wrapped.get(column)) {
                appendText(pageContent(), cellLine, BODY_SIZE, header, x + CELL_PADDING, textY);
                textY -= LEADING;
            }
            x += widths[column];
        }
        pageContent().append("0.8 G 0.5 w ").append(MARGIN).append(' ').append(top - rowHeight).append(" m ")
                .append(MARGIN + sum(widths)).append(' ').append(top - rowHeight).append(" l S 0 G\n");
        y = top - rowHeight;
    }

    private void line(String text, float size, boolean bold, float x) {
        appendText(pageContent(), text, size, bold, x, y - size);
        y -= size + 4;
    }

    private void ensureSpace(float needed) {
        if (y - needed < MARGIN + FOOTER_HEIGHT) {
            newPage();
        }
    }

    private void newPage() {
        pages.add(new StringBuilder());
        y = PAGE_HEIGHT - MARGIN;
    }

    private StringBuilder pageContent() {
        return pages.get(pages.size() - 1);
    }

    private static void appendText(StringBuilder content, String text, float size, boolean bold, float x, float y) {
        content.append("BT /").append(bold ? "F2" : "F1").append(' ').append(size).append(" Tf 1 0 0 1 ")
                .append(x).append(' ').append(y).append(" Tm (").append(escape(sanitize(text))).append(") Tj ET\n");
    }

    private static float usableWidth() {
        return PAGE_WIDTH - 2 * MARGIN;
    }

    private static float sum(float[] values) {
        float total = 0;
        for (float value : values) {
            total += value;
        }
        return total;
    }

    static List<String> wrap(String text, float width, float fontSize) {
        int maxChars = Math.max(4, (int) (width / (fontSize * CHAR_WIDTH_RATIO)));
        List<String> lines = new ArrayList<>();
        String clean = sanitize(text == null ? "" : text);
        for (String paragraph : clean.split("\n", -1)) {
            StringBuilder current = new StringBuilder();
            for (String word : paragraph.split(" ")) {
                String piece = word;
                while (piece.length() > maxChars) {
                    if (current.length() > 0) {
                        lines.add(current.toString());
                        current.setLength(0);
                    }
                    lines.add(piece.substring(0, maxChars));
                    piece = piece.substring(maxChars);
                }
                if (current.length() == 0) {
                    current.append(piece);
                } else if (current.length() + 1 + piece.length() <= maxChars) {
                    current.append(' ').append(piece);
                } else {
                    lines.add(current.toString());
                    current = new StringBuilder(piece);
                }
            }
            lines.add(current.toString());
        }
        return lines;
    }

    static String sanitize(String text) {
        StringBuilder clean = new StringBuilder(text.length());
        for (char character : text.toCharArray()) {
            switch (character) {
                case '\u2082' -> clean.append('2');
                case '\u2265' -> clean.append(">=");
                case '\u2264' -> clean.append("<=");
                case '\u2192' -> clean.append("->");
                case '\u202f', '\u00a0', '\u2009' -> clean.append(' ');
                case '\r', '\t' -> clean.append(' ');
                case '\n' -> clean.append('\n');
                default -> clean.append(isWinAnsi(character) ? character : '?');
            }
        }
        return clean.toString();
    }

    private static boolean isWinAnsi(char character) {
        if (character >= 0x20 && character <= 0x7e) {
            return true;
        }
        if (character >= 0xa0 && character <= 0xff) {
            return true;
        }
        return "\u20ac\u201a\u0192\u201e\u2026\u2020\u2021\u02c6\u2030\u0160\u2039\u0152\u017d\u2018\u2019\u201c\u201d\u2022\u2013\u2014\u02dc\u2122\u0161\u203a\u0153\u017e\u0178"
                .indexOf(character) >= 0;
    }

    private static String escape(String text) {
        return text.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)").replace("\n", " ");
    }
}
