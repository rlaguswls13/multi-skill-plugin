package com.msp.fmt.covparser;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.StringReader;
import java.util.Objects;

/**
 * Pure Java 21 parser for LCOV info files and JaCoCo XML coverage reports (XXE-safe).
 */
public final class LcovJacocoCoverageParser {

    public record CoverageSummary(int linesFound, int linesHit, int branchesFound, int branchesHit, int files) {
        public double lineCoveragePercent() {
            return linesFound == 0 ? 100.0 : (linesHit * 100.0) / linesFound;
        }

        public double branchCoveragePercent() {
            return branchesFound == 0 ? 100.0 : (branchesHit * 100.0) / branchesFound;
        }
    }

    private LcovJacocoCoverageParser() {
    }

    public static CoverageSummary parseLcov(String lcov) {
        Objects.requireNonNull(lcov, "lcov must not be null");
        int lf = 0, lh = 0, brf = 0, brh = 0, files = 0;
        for (String raw : lcov.split("\\R")) {
            String line = raw.trim();
            if (line.startsWith("SF:")) files++;
            else if (line.startsWith("LF:")) lf += Integer.parseInt(line.substring(3).trim());
            else if (line.startsWith("LH:")) lh += Integer.parseInt(line.substring(3).trim());
            else if (line.startsWith("BRF:")) brf += Integer.parseInt(line.substring(4).trim());
            else if (line.startsWith("BRH:")) brh += Integer.parseInt(line.substring(4).trim());
        }
        return new CoverageSummary(lf, lh, brf, brh, files);
    }

    public static CoverageSummary parseJacocoXml(String xml) {
        Objects.requireNonNull(xml, "xml must not be null");
        try {
            DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
            dbf.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            dbf.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            dbf.setFeature("http://xml.org/sax/features/external-general-entities", false);
            dbf.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            Document doc = dbf.newDocumentBuilder().parse(new InputSource(new StringReader(xml)));
            Element root = doc.getDocumentElement();
            int lf = 0, lh = 0, brf = 0, brh = 0;
            NodeList children = root.getChildNodes();
            for (int i = 0; i < children.getLength(); i++) {
                if (children.item(i) instanceof Element el && "counter".equals(el.getTagName())) {
                    String type = el.getAttribute("type");
                    int missed = Integer.parseInt(el.getAttribute("missed"));
                    int covered = Integer.parseInt(el.getAttribute("covered"));
                    if ("LINE".equals(type)) {
                        lf = missed + covered;
                        lh = covered;
                    } else if ("BRANCH".equals(type)) {
                        brf = missed + covered;
                        brh = covered;
                    }
                }
            }
            int files = root.getElementsByTagName("sourcefile").getLength();
            return new CoverageSummary(lf, lh, brf, brh, files);
        } catch (Exception e) {
            throw new IllegalArgumentException("Failed to parse JaCoCo XML: " + e.getMessage(), e);
        }
    }
}
