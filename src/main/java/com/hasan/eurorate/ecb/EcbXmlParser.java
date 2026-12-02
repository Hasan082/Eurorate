package com.hasan.eurorate.ecb;

import org.springframework.stereotype.Component;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import java.io.IOException;
import java.io.StringReader;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

@Component
public class EcbXmlParser {
    private static final Pattern CURRENCY_CODE = Pattern.compile("[A-Z]{3}");

    public EcbSnapshot parse(String xml) {
        if (xml == null || xml.isBlank()) {
            throw new EcbParseException("Ecb XML is null or empty");
        }
        Document document = readDocument(xml);
        Element dateCube = findDateCube(document);
        LocalDate date = parseDate(dateCube.getAttribute("time"));
        Map<String, BigDecimal> rates = readRates(dateCube);
        return new EcbSnapshot(date, rates);
    }

    private Document readDocument(String xml) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setXIncludeAware(false);
            factory.setExpandEntityReferences(false);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
            return factory.newDocumentBuilder().parse(new InputSource(new StringReader(xml)));

        } catch (ParserConfigurationException | IOException | SAXException e) {
            throw new EcbParseException("Could not parse XML document", e);
        }
    }

    private Element findDateCube(Document document) {
        NodeList nodes = document.getElementsByTagNameNS("*", "Cube");
        Element found = null;
        for (int i = 0; i < nodes.getLength(); i++) {
            Element cube = (Element) nodes.item(i);
            if (cube.hasAttribute("time")) {
                if (found != null) {
                    throw new EcbParseException("Found more than one Cube element");
                }
                found = cube;
            }
        }
        if (found == null) {
            throw new EcbParseException("Could not find Cube element");
        }
        return found;
    }

    private LocalDate parseDate(String time) {
        try {
            return LocalDate.parse(time);
        } catch (DateTimeParseException e) {
            throw new EcbParseException("Could not parse date", e);
        }
    }

    private Map<String, BigDecimal> readRates(Element dateCube) {
        Map<String, BigDecimal> rates = new LinkedHashMap<>();
        NodeList children = dateCube.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            Node node = children.item(i);
            if (node instanceof Element cube && "Cube".equals(cube.getLocalName())) {
                String currency = cube.getAttribute("currency");
                if (!CURRENCY_CODE.matcher(currency).matches()) {
                    throw new EcbParseException("Invalid currency code in ECB XML");
                }
                BigDecimal rate = parseRate(currency, cube.getAttribute("rate"));
                if (rates.putIfAbsent(currency, rate) != null) {
                    throw new EcbParseException("Duplicate rate for currency: " + currency);
                }
            }
        }
        if (rates.isEmpty()) {
            throw new EcbParseException("Could not find any Rate for currency code");
        }
        return rates;
    }

    private BigDecimal parseRate(String currency, String text) {
        try {
            BigDecimal rate = new BigDecimal(text);
            if (rate.signum() <= 0) {
                throw new EcbParseException("Invalid rate for currency: " + currency);
            }
            return rate;
        } catch (NumberFormatException e) {
            throw new EcbParseException("Invalid rate for currency: " + currency, e);
        }
    }


}
