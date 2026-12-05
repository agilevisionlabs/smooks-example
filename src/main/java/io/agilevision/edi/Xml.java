package io.agilevision.edi;

import org.w3c.dom.Document;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.stream.XMLOutputFactory;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamWriter;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathFactory;
import java.io.StringReader;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Builds the XML that Smooks turns into EDI, and reads values from the XML that Smooks
 * makes of EDI.
 */
public final class Xml {

    /** An element with either text or children. */
    public record Element(String name, String text, List<Element> children) {
    }

    private Xml() {
    }

    /** An element holding text, or nothing at all when the text is null (an omitted EDI element). */
    public static Element el(String name, String text) {
        return text == null ? null : new Element(name, text, List.of());
    }

    /** An element holding the given children; null children are left out. */
    public static Element el(String name, Element... children) {
        return new Element(name, null, Arrays.stream(children).filter(Objects::nonNull).toList());
    }

    /** An element holding the given children; null children are left out. */
    public static Element el(String name, List<Element> children) {
        return el(name, children.toArray(Element[]::new));
    }

    /**
     * Writes the element as an XML document. A name with a prefix, such as {@code D96A:ORDERS},
     * is written in the namespace that {@code namespaces} gives for that prefix.
     */
    public static String render(Element root, Map<String, String> namespaces) {
        StringWriter out = new StringWriter();
        try {
            XMLStreamWriter writer = XMLOutputFactory.newInstance().createXMLStreamWriter(out);
            write(writer, root, namespaces, true);
            writer.close();
        } catch (XMLStreamException e) {
            throw new IllegalStateException(e);
        }
        return out.toString();
    }

    private static void write(XMLStreamWriter writer, Element element, Map<String, String> namespaces,
                              boolean root) throws XMLStreamException {
        int colon = element.name().indexOf(':');
        if (colon < 0) {
            writer.writeStartElement(element.name());
        } else {
            String prefix = element.name().substring(0, colon);
            writer.writeStartElement(prefix, element.name().substring(colon + 1), namespaces.get(prefix));
        }
        if (root) {
            for (Map.Entry<String, String> ns : namespaces.entrySet()) {
                writer.writeNamespace(ns.getKey(), ns.getValue());
            }
        }
        if (element.text() != null) {
            writer.writeCharacters(element.text());
        }
        for (Element child : element.children()) {
            write(writer, child, namespaces, false);
        }
        writer.writeEndElement();
    }

    /** The text of the first node the XPath selects, or null. Paths name elements without prefixes. */
    public static String value(String xml, String xpath) {
        List<String> values = values(xml, xpath);
        return values.isEmpty() ? null : values.getFirst();
    }

    /** The text of every node the XPath selects. Paths name elements without prefixes. */
    public static List<String> values(String xml, String xpath) {
        try {
            // Read without namespaces so that //BGM/E1004 matches whatever prefix the message uses.
            Document document = DocumentBuilderFactory.newInstance().newDocumentBuilder()
                    .parse(new InputSource(new StringReader(xml)));
            NodeList nodes = (NodeList) XPathFactory.newInstance().newXPath()
                    .evaluate(xpath, document, XPathConstants.NODESET);
            List<String> values = new ArrayList<>();
            for (int i = 0; i < nodes.getLength(); i++) {
                values.add(nodes.item(i).getTextContent());
            }
            return values;
        } catch (Exception e) {
            throw new IllegalArgumentException("Cannot evaluate " + xpath, e);
        }
    }
}
