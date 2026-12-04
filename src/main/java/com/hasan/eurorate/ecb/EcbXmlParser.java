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
import java.util.*;
import java.util.regex.Pattern;


@Component
public class EcbXmlParser {
    private static final Pattern CURRENCY_CODE = Pattern.compile("[A-Z]{3}");
    private static final int MAX_SNAPSHOTS = 400;

    public EcbSnapshot parse(String xml) {
        List<EcbSnapshot> snapshots = parseAll(xml);
        if (snapshots.size() != 1) {
            throw new EcbParseException("There should be exactly one snapshot");
        }
        return snapshots.getFirst();
    }

    public List<EcbSnapshot> parseAll(String xml) {
        if (xml == null || xml.isBlank()) {
            throw new EcbParseException("Ecb XML is null or empty");
        }
        Document document = readDocument(xml);
        List<Element> dateCubes = findDateCubes(document);
        if (dateCubes.isEmpty()) {
            throw new EcbParseException("Could not find Cube element");
        }
        if (dateCubes.size() > MAX_SNAPSHOTS) {
            throw new EcbParseException("Too many dated Cube elements");
        }
        List<EcbSnapshot> snapshots = new ArrayList<>();
        Set<LocalDate> seen = new HashSet<>();
        for (Element dateCube : dateCubes) {
            LocalDate date = parseDate(dateCube.getAttribute("time"));
            if (!seen.add(date)) {
                throw new EcbParseException("Duplicate date in ECB XML");
            }
            snapshots.add(new EcbSnapshot(date, readRates(dateCube)));
        }
        return snapshots;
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

    private List<Element> findDateCubes(Document document) {
        NodeList nodes = document.getElementsByTagNameNS("*", "Cube");
        List<Element> result = new ArrayList<>();
        for (int i = 0; i < nodes.getLength(); i++) {
            Element cube = (Element) nodes.item(i);
            if (cube.hasAttribute("time")) {
                result.add(cube);
            }
        }
        return result;
    }


}
