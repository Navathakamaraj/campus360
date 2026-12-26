package com.campus360.util;

import com.campus360.exception.BusinessRuleException;
import org.springframework.stereotype.Component;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Pure-Java, XXE-hardened, XSS-escaped DOCX to HTML preview converter.
 * Renders paragraphs, headings, bold/italic/underline runs, and tables directly for inline browser preview.
 */
@Component
public class DocxPreviewConverter {

    private static final long MAX_XML_BYTES = 8 * 1024 * 1024L;

    public String convertToSafeHtml(Path docxPath, String title) {
        try (ZipFile zip = new ZipFile(docxPath.toFile())) {
            ZipEntry entry = zip.getEntry("word/document.xml");
            if (entry == null) {
                throw new BusinessRuleException("This DOCX file does not contain a readable document body");
            }
            if (entry.getSize() > MAX_XML_BYTES) {
                throw new BusinessRuleException("DOCX document content is too large to preview inline");
            }
            Document doc;
            try (InputStream is = zip.getInputStream(entry)) {
                DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
                factory.setNamespaceAware(true);
                factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
                factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
                setOptionalFeature(factory, "http://xml.org/sax/features/external-general-entities", false);
                setOptionalFeature(factory, "http://xml.org/sax/features/external-parameter-entities", false);
                factory.setXIncludeAware(false);
                factory.setExpandEntityReferences(false);
                doc = factory.newDocumentBuilder().parse(is);
            }

            StringBuilder body = new StringBuilder();
            NodeList bodies = doc.getElementsByTagNameNS("*", "body");
            if (bodies.getLength() > 0) {
                Node bodyNode = bodies.item(0);
                NodeList children = bodyNode.getChildNodes();
                for (int i = 0; i < children.getLength(); i++) {
                    Node child = children.item(i);
                    if (child.getNodeType() != Node.ELEMENT_NODE) continue;
                    String local = child.getLocalName();
                    if ("p".equals(local)) {
                        renderParagraph((Element) child, body);
                    } else if ("tbl".equals(local)) {
                        renderTable((Element) child, body);
                    }
                }
            }
            if (body.isEmpty()) {
                body.append("<p class=\"empty\">No text content found in this document.</p>");
            }
            return wrapDocument(title, body.toString());
        } catch (BusinessRuleException ex) {
            throw ex;
        } catch (IOException ex) {
            throw new BusinessRuleException("Failed to open DOCX archive for preview");
        } catch (Exception ex) {
            throw new BusinessRuleException("Could not parse DOCX file for inline preview");
        }
    }

    private void setOptionalFeature(DocumentBuilderFactory factory, String feature, boolean value) {
        try {
            factory.setFeature(feature, value);
        } catch (Exception ignored) {
            // Parser does not support this optional feature; disallow-doctype-decl and secure processing remain active
        }
    }

    private void renderParagraph(Element p, StringBuilder out) {
        String tag = detectHeadingTag(p);
        StringBuilder runsHtml = new StringBuilder();
        NodeList children = p.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            Node child = children.item(i);
            if (child.getNodeType() != Node.ELEMENT_NODE) continue;
            if ("r".equals(child.getLocalName())) {
                renderRun((Element) child, runsHtml);
            } else if ("hyperlink".equals(child.getLocalName())) {
                NodeList linkChildren = child.getChildNodes();
                for (int j = 0; j < linkChildren.getLength(); j++) {
                    if (linkChildren.item(j).getNodeType() == Node.ELEMENT_NODE
                        && "r".equals(linkChildren.item(j).getLocalName())) {
                        renderRun((Element) linkChildren.item(j), runsHtml);
                    }
                }
            }
        }
        String content = runsHtml.toString();
        if (content.isBlank()) {
            out.append("<p>&nbsp;</p>\n");
        } else {
            out.append('<').append(tag).append('>').append(content).append("</").append(tag).append(">\n");
        }
    }

    private String detectHeadingTag(Element p) {
        NodeList pPr = p.getElementsByTagNameNS("*", "pStyle");
        if (pPr.getLength() > 0) {
            Element styleEl = (Element) pPr.item(0);
            String val = styleEl.getAttribute("w:val");
            if (val.isEmpty()) val = styleEl.getAttribute("val");
            if (val != null) {
                String lower = val.toLowerCase();
                if (lower.startsWith("heading1") || lower.equals("title")) return "h1";
                if (lower.startsWith("heading2") || lower.equals("subtitle")) return "h2";
                if (lower.startsWith("heading3")) return "h3";
                if (lower.startsWith("heading")) return "h4";
            }
        }
        return "p";
    }

    private void renderRun(Element r, StringBuilder out) {
        boolean bold = false, italic = false, underline = false;
        NodeList rPrList = r.getElementsByTagNameNS("*", "rPr");
        if (rPrList.getLength() > 0) {
            Element rPr = (Element) rPrList.item(0);
            bold = hasToggle(rPr, "b");
            italic = hasToggle(rPr, "i");
            underline = hasElement(rPr, "u");
        }
        StringBuilder text = new StringBuilder();
        NodeList children = r.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            Node child = children.item(i);
            if (child.getNodeType() != Node.ELEMENT_NODE) continue;
            String local = child.getLocalName();
            if ("t".equals(local)) {
                text.append(escapeHtml(child.getTextContent()));
            } else if ("tab".equals(local)) {
                text.append("&emsp;");
            } else if ("br".equals(local)) {
                text.append("<br/>");
            }
        }
        if (text.isEmpty()) return;
        String chunk = text.toString();
        if (underline) chunk = "<u>" + chunk + "</u>";
        if (italic) chunk = "<em>" + chunk + "</em>";
        if (bold) chunk = "<strong>" + chunk + "</strong>";
        out.append(chunk);
    }

    private void renderTable(Element tbl, StringBuilder out) {
        out.append("<table>\n");
        NodeList rows = tbl.getChildNodes();
        boolean firstRow = true;
        for (int i = 0; i < rows.getLength(); i++) {
            Node row = rows.item(i);
            if (row.getNodeType() != Node.ELEMENT_NODE || !"tr".equals(row.getLocalName())) continue;
            out.append("<tr>");
            NodeList cells = row.getChildNodes();
            String cellTag = firstRow ? "th" : "td";
            for (int j = 0; j < cells.getLength(); j++) {
                Node cell = cells.item(j);
                if (cell.getNodeType() != Node.ELEMENT_NODE || !"tc".equals(cell.getLocalName())) continue;
                out.append('<').append(cellTag).append('>');
                NodeList cellKids = cell.getChildNodes();
                for (int k = 0; k < cellKids.getLength(); k++) {
                    Node ck = cellKids.item(k);
                    if (ck.getNodeType() == Node.ELEMENT_NODE && "p".equals(ck.getLocalName())) {
                        renderParagraph((Element) ck, out);
                    }
                }
                out.append("</").append(cellTag).append('>');
            }
            out.append("</tr>\n");
            firstRow = false;
        }
        out.append("</table>\n");
    }

    private boolean hasElement(Element parent, String localName) {
        return parent.getElementsByTagNameNS("*", localName).getLength() > 0;
    }

    private boolean hasToggle(Element parent, String localName) {
        NodeList list = parent.getElementsByTagNameNS("*", localName);
        if (list.getLength() == 0) return false;
        Element el = (Element) list.item(0);
        String val = el.getAttribute("w:val");
        if (val.isEmpty()) val = el.getAttribute("val");
        return !"0".equals(val) && !"false".equalsIgnoreCase(val);
    }

    private String escapeHtml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&#39;");
    }

    private String wrapDocument(String title, String bodyHtml) {
        return """
            <!doctype html>
            <html lang="en">
            <head>
              <meta charset="UTF-8" />
              <title>%s</title>
              <style>
                body { font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif; color: #1f2937; line-height: 1.6; max-width: 820px; margin: 0 auto; padding: 24px 28px; background: #ffffff; }
                h1 { font-size: 1.6rem; margin: 0.8em 0 0.4em; border-bottom: 1px solid #e5e7eb; padding-bottom: 6px; }
                h2 { font-size: 1.3rem; margin: 0.8em 0 0.4em; }
                h3 { font-size: 1.1rem; margin: 0.7em 0 0.3em; }
                p { margin: 0.4em 0; }
                table { border-collapse: collapse; width: 100%%; margin: 12px 0; font-size: 0.94rem; }
                th, td { border: 1px solid #d1d5db; padding: 6px 10px; vertical-align: top; text-align: left; }
                th { background: #f3f4f6; font-weight: 600; }
                .empty { color: #6b7280; font-style: italic; }
              </style>
            </head>
            <body>
            %s
            </body>
            </html>
            """.formatted(escapeHtml(title), bodyHtml);
    }
}
