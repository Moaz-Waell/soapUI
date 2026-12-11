// =====================================================================
//  JUnitToHtml: turns the JUnit XML files written by SoapUI's testrunner
//  into one readable HTML page.
//  Run with:  java JUnitToHtml.java <reportsFolder> <output.html>
//  Why: SoapUI Open Source writes JUnit XML only. The HTML report is a
//  ReadyAPI (paid) feature, so we build a tiny one ourselves.
// =====================================================================

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class JUnitToHtml {

    public static void main(String[] args) throws Exception {
        File folder = new File(args.length > 0 ? args[0] : "reports");
        File output = new File(args.length > 1 ? args[1] : "reports/report.html");

        File[] xmlFiles = folder.listFiles((dir, name) -> name.endsWith(".xml"));
        if (xmlFiles == null || xmlFiles.length == 0) {
            System.out.println("No JUnit XML files found in " + folder.getAbsolutePath());
            return;
        }
        java.util.Arrays.sort(xmlFiles);

        StringBuilder rows = new StringBuilder();
        int total = 0, failed = 0;

        for (File f : xmlFiles) {
            Document doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(f);
            NodeList suites = doc.getElementsByTagName("testsuite");
            for (int s = 0; s < suites.getLength(); s++) {
                Element suite = (Element) suites.item(s);
                String suiteName = suite.getAttribute("name");
                NodeList cases = suite.getElementsByTagName("testcase");
                for (int c = 0; c < cases.getLength(); c++) {
                    Element tc = (Element) cases.item(c);
                    total++;
                    String problem = firstProblem(tc);
                    boolean ok = problem == null;
                    if (!ok) failed++;
                    rows.append("<tr class='").append(ok ? "pass" : "fail").append("'>")
                        .append("<td>").append(ok ? "PASS" : "FAIL").append("</td>")
                        .append("<td>").append(html(suiteName)).append("</td>")
                        .append("<td>").append(html(tc.getAttribute("name"))).append("</td>")
                        .append("<td>").append(html(tc.getAttribute("time"))).append(" s</td>")
                        .append("<td><pre>").append(ok ? "" : html(problem)).append("</pre></td>")
                        .append("</tr>\n");
                }
            }
        }

        String page = "<!DOCTYPE html><html><head><meta charset='utf-8'><title>SoapUI Test Report</title><style>"
            + "body{font-family:Segoe UI,Arial,sans-serif;margin:32px;color:#1d2433}"
            + "h1{margin:0 0 4px}.sub{color:#667;margin-bottom:20px}"
            + ".tiles{display:flex;gap:12px;margin-bottom:20px}.tile{padding:14px 20px;border-radius:10px;background:#f2f4f8;font-size:15px}"
            + ".tile b{display:block;font-size:28px}.ok b{color:#1a7f37}.bad b{color:#cf222e}"
            + "table{border-collapse:collapse;width:100%}th,td{text-align:left;padding:8px 10px;border-bottom:1px solid #e3e6ec;vertical-align:top}"
            + "th{background:#1d2433;color:#fff}tr.pass td:first-child{color:#1a7f37;font-weight:700}"
            + "tr.fail{background:#fff1f0}tr.fail td:first-child{color:#cf222e;font-weight:700}"
            + "pre{white-space:pre-wrap;margin:0;font-size:12px;max-height:220px;overflow:auto}"
            + "</style></head><body>"
            + "<h1>Campus Enrollment API · SoapUI Test Report</h1>"
            + "<div class='sub'>Generated " + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")) + " from SoapUI JUnit XML</div>"
            + "<div class='tiles'><div class='tile'><b>" + total + "</b>test cases</div>"
            + "<div class='tile ok'><b>" + (total - failed) + "</b>passed</div>"
            + "<div class='tile bad'><b>" + failed + "</b>failed</div></div>"
            + "<table><tr><th>Result</th><th>TestSuite</th><th>TestCase</th><th>Time</th><th>Why it failed</th></tr>"
            + rows + "</table></body></html>";

        Files.write(output.toPath(), page.getBytes(StandardCharsets.UTF_8));
        System.out.println("Report written to " + output.getAbsolutePath() + "  (" + total + " test cases, " + failed + " failed)");
    }

    // Returns the failure or error text of a test case, or null if it passed
    static String firstProblem(Element tc) {
        for (String tag : new String[]{"failure", "error"}) {
            NodeList list = tc.getElementsByTagName(tag);
            if (list.getLength() > 0) {
                Element e = (Element) list.item(0);
                String text = e.getTextContent().replaceAll("<[^>]+>", " ").replaceAll("[ \\t]+", " ").trim();
                String msg = e.getAttribute("message");
                return (msg.isEmpty() ? "" : msg + "\n") + text;
            }
        }
        return null;
    }

    static String html(String s) {
        return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
