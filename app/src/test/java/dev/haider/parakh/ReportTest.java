package dev.haider.parakh;

import org.junit.Test;
import java.util.ArrayList;
import java.util.Collections;
import static org.junit.Assert.*;

public class ReportTest {
    @Test public void roundTripPreservesFailuresAndManualChecks() {
        var items = new ArrayList<Finding>();
        for (var test : dev.haider.parakh.Test.values()) {
            Status status = switch (test) {
                case BUTTONS -> Status.FAIL;
                case PTA -> Status.REVIEW;
                default -> Status.PASS;
            };
            items.add(new Finding(test, status, "Check · " + test.getLabel()));
        }
        Report report = new Report(1700000000000L, "Galaxy \"23\"", items);
        assertEquals(report, Report.Companion.decode(report.encode()));
        assertEquals("6 of 8 passed", report.getSummary());
        assertTrue(report.text().indexOf("Buttons") < report.text().indexOf("Display"));
        assertTrue(report.text().contains("Check manually"));
    }

    @Test public void skippedSingleCheckCannotPass() {
        Finding skipped = new Finding(dev.haider.parakh.Test.DISPLAY, Status.SKIP, "Skipped");
        Report report = new Report(1700000000000L, "Pixel", Collections.singletonList(skipped));
        assertEquals(report, Report.Companion.decode(report.encode()));
        assertEquals("0 of 1 passed", report.getSummary());
    }
}
