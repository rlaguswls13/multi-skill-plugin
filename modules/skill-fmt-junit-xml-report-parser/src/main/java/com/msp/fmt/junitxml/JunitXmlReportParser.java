package com.msp.fmt.junitxml;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * XXE-safe pure Java 21 JUnit XML test report parser.
 */
public final class JunitXmlReportParser {

    public record FailureInfo(String className, String testName, String type, String message) {
    }

    public record TestSuiteReport(String name, int tests, int failures, int errors, int skipped,
                                  double timeSeconds, List<FailureInfo> failedCases) {
        public TestSuiteReport {
            failedCases = List.copyOf(failedCases);
        }

        public boolean passed() {
            return failures == 0 && errors == 0;
        }
    }

    private JunitXmlReportParser() {
    }

    public static TestSuiteReport parse(String xml) {
        Objects.requireNonNull(xml, "xml must not be null");
        try {
            DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
            dbf.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            dbf.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            dbf.setFeature("http://xml.org/sax/features/external-general-entities", false);
            dbf.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            Document doc = dbf.newDocumentBuilder().parse(new InputSource(new StringReader(xml)));
            Element root = doc.getDocumentElement();
            String name = root.getAttribute("name");
            int tests = parseInt(root.getAttribute("tests"));
            int failures = parseInt(root.getAttribute("failures"));
            int errors = parseInt(root.getAttribute("errors"));
            int skipped = parseInt(root.getAttribute("skipped"));
            double time = parseDouble(root.getAttribute("time"));

            List<FailureInfo> failedCases = new ArrayList<>();
            NodeList cases = root.getElementsByTagName("testcase");
            for (int i = 0; i < cases.getLength(); i++) {
                Element tc = (Element) cases.item(i);
                NodeList failNodes = tc.getElementsByTagName("failure");
                if (failNodes.getLength() > 0) {
                    Element f = (Element) failNodes.item(0);
                    failedCases.add(new FailureInfo(tc.getAttribute("classname"), tc.getAttribute("name"),
                            f.getAttribute("type"), f.getAttribute("message")));
                }
                NodeList errNodes = tc.getElementsByTagName("error");
                if (errNodes.getLength() > 0) {
                    Element e = (Element) errNodes.item(0);
                    failedCases.add(new FailureInfo(tc.getAttribute("classname"), tc.getAttribute("name"),
                            e.getAttribute("type"), e.getAttribute("message")));
                }
            }
            return new TestSuiteReport(name, tests, failures, errors, skipped, time, failedCases);
        } catch (Exception e) {
            throw new IllegalArgumentException("Failed to parse JUnit XML: " + e.getMessage(), e);
        }
    }

    private static int parseInt(String s) {
        return (s == null || s.isBlank()) ? 0 : Integer.parseInt(s.trim());
    }

    private static double parseDouble(String s) {
        return (s == null || s.isBlank()) ? 0.0 : Double.parseDouble(s.trim());
    }
}
