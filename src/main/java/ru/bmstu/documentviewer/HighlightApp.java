package ru.bmstu.documentviewer;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTR;


public final class HighlightApp {
    private static final class Segment {
        final int runIndex;
        final XWPFRun run;
        final String text;
        final int offset;

        Segment(int runIndex, XWPFRun run, String text, int offset) {
            this.runIndex = runIndex;
            this.run = run;
            this.text = text;
            this.offset = offset;
        }
    }

    private HighlightApp() {}

    public static void main(String[] args) {
        if (args.length != 3 || args[2].isBlank() || args[2].indexOf(10) >= 0) {
            System.err.println("Аргументы: исходный.docx результат.docx слово");
            System.exit(2);
        }
        try {
            int count = highlight(Path.of(args[0]), Path.of(args[1]), args[2]);
            System.out.printf("Совпадений: %d. Результат: %s%n", count, args[1]);
        } catch (Exception error) {
            System.err.println(error.getMessage());
            System.exit(1);
        }
    }

    private static int highlight(Path input, Path output, String query) throws Exception {
        output = output.toAbsolutePath().normalize();
        if (input.toRealPath().equals(output)
                || Files.exists(output) && Files.isSameFile(input, output)) {
            throw new IllegalArgumentException("Укажите другой путь для копии.");
        }
        Path temporary = Files.createTempFile(output.getParent(), "highlight-", ".docx");
        int count = 0;
        try {
            try (var source = Files.newInputStream(input);
                 var document = new XWPFDocument(source);
                 var target = Files.newOutputStream(temporary)) {
                if (!document.getTables().isEmpty() || !document.getAllPictures().isEmpty()) {
                    throw new IllegalArgumentException("Ожидается DOCX без таблиц и изображений.");
                }
                for (var paragraph : document.getParagraphs()) {
                    count += highlightParagraph(paragraph, query);
                }
                document.write(target);
            }
            Files.move(temporary, output, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temporary);
        }
        return count;
    }

    private static int highlightParagraph(XWPFParagraph paragraph, String query) {
        var runs = List.copyOf(paragraph.getRuns());
        var segments = new ArrayList<Segment>();
        var text = new StringBuilder();
        for (int i = 0; i < runs.size(); i++) {
            var run = runs.get(i);
            String value = simpleText(run);
            if (value == null) {
                // A field, link or break separates text spans.
                text.append('\n');
            } else if (!value.isEmpty()) {
                segments.add(new Segment(i, run, value, text.length()));
                text.append(value);
            }
        }

        boolean[] selected = new boolean[text.length()];
        int count = 0;
        for (int start = text.indexOf(query); start >= 0; start = text.indexOf(query, start + query.length())) {
            java.util.Arrays.fill(selected, start, start + query.length(), true);
            count++;
        }
        for (int i = segments.size() - 1; i >= 0; i--) {
            apply(paragraph, segments.get(i), selected);
        }
        return count;
    }

    private static String simpleText(XWPFRun run) {
        if (run.getClass() != XWPFRun.class) {
            return null;
        }
        CTR xml = run.getCTR();
        var children = xml.getDomNode().getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            var child = children.item(i);
            if (child.getNodeType() == org.w3c.dom.Node.ELEMENT_NODE
                    && !List.of("t", "rPr").contains(child.getLocalName())) {
                return null;
            }
        }
        var value = new StringBuilder();
        for (var part : xml.getTList()) {
            value.append(part.getStringValue());
        }
        return value.toString();
    }

    private static void apply(XWPFParagraph paragraph, Segment segment, boolean[] selected) {
        int length = segment.text.length();
        int offset = segment.offset;
        boolean containsMatch = false;
        for (int i = 0; i < length; i++) {
            containsMatch |= selected[offset + i];
        }
        if (!containsMatch) {
            return;
        }

        CTR original = (CTR) segment.run.getCTR().copy();
        paragraph.removeRun(segment.runIndex);
        int position = segment.runIndex;
        for (int start = 0; start < length;) {
            boolean highlighted = selected[offset + start];
            int end = start + 1;
            while (end < length && selected[offset + end] == highlighted) {
                end++;
            }
            var part = paragraph.insertNewRun(position++);
            if (original.isSetRPr()) {
                part.getCTR().setRPr(original.getRPr());
            }
            part.setText(segment.text.substring(start, end));
            if (highlighted) {
                part.setTextHighlightColor("yellow");
            }
            start = end;
        }
    }
}
