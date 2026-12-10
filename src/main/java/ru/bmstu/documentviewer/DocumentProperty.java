package ru.bmstu.documentviewer;

import java.io.IOException;
import java.io.StringWriter;
import java.nio.file.Path;
import java.util.Set;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.TransformerConfigurationException;
import javax.xml.transform.sax.SAXTransformerFactory;
import javax.xml.transform.stream.StreamResult;
import org.apache.tika.exception.TikaException;
import org.apache.tika.io.TikaInputStream;
import org.apache.tika.metadata.Metadata;
import org.apache.tika.parser.AutoDetectParser;
import org.xml.sax.Attributes;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.AttributesImpl;
import org.xml.sax.helpers.XMLFilterImpl;

public final class DocumentProperty {
    private static final Set<String> PREVIEW_ELEMENTS = Set.of(
            "html", "head", "title", "body", "section", "div", "p", "span", "br",
            "h1", "h2", "h3", "h4", "h5", "h6", "b", "strong", "i", "em", "u",
            "ul", "ol", "li", "dl", "dt", "dd", "blockquote", "pre", "code", "hr",
            "table", "thead", "tbody", "tfoot", "tr", "th", "td", "caption");
    private final Path path;

    public DocumentProperty(String path) {
        this.path = Path.of(path);
    }

    public String getHTML() throws IOException, TransformerConfigurationException,
            SAXException, TikaException {
        // Преобразуем события SAX от Tika в строку HTML для редактора JavaFX.
        var out = new StringWriter();
        var factory = (SAXTransformerFactory) SAXTransformerFactory.newInstance();
        var html = factory.newTransformerHandler();
        html.getTransformer().setOutputProperty(OutputKeys.METHOD, "html");
        html.getTransformer().setOutputProperty(OutputKeys.INDENT, "yes");
        html.getTransformer().setOutputProperty(OutputKeys.ENCODING, "UTF-8");
        html.setResult(new StreamResult(out));

        // Оставляем разметку текста и таблиц. Атрибуты документа, в том числе
        // адреса внешних ресурсов и обработчики событий, в окно не передаются.
        var preview = new XMLFilterImpl() {
            @Override
            public void startElement(String uri, String localName, String qName, Attributes attributes)
                    throws SAXException {
                if (PREVIEW_ELEMENTS.contains(localName)) {
                    super.startElement("", localName, localName, new AttributesImpl());
                }
            }

            @Override
            public void endElement(String uri, String localName, String qName) throws SAXException {
                if (PREVIEW_ELEMENTS.contains(localName)) {
                    super.endElement("", localName, localName);
                }
            }
        };
        preview.setContentHandler(html);

        // Tika определяет формат, а поток закрывается даже при ошибке разбора.
        var metadata = new Metadata();
        try (var input = TikaInputStream.get(path, metadata)) {
            new AutoDetectParser().parse(input, preview, metadata);
        }
        return out.toString();
    }
}

