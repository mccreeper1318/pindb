package org.pindb.service;

import org.junit.jupiter.api.Test;
import org.pindb.model.PrintMargins;

import java.awt.print.PageFormat;
import java.awt.print.Paper;

import static org.junit.jupiter.api.Assertions.*;

class PrintGeometryTest {
    @Test
    void presetsAndDefaultAreCorrectAndHardwareMinimumsAreAppliedPerSide() {
        assertEquals(new PrintMargins(72, 72, 72, 72), PrintMargins.NORMAL);
        assertEquals(PrintMargins.NARROW, PrintMargins.DEFAULT);
        assertEquals(new PrintMargins(36, 36, 36, 36), PrintMargins.NARROW);
        assertEquals(new PrintMargins(108, 108, 108, 108), PrintMargins.WIDE);
        PrintMargins requested = PrintMargins.fromInches(0.25, 1.5, 0.5, 1);
        PrintGeometry geometry = PrintGeometry.resolve(612, 792, requested, new PrintMargins(24, 10, 42, 8));
        assertEquals(new PrintMargins(24, 108, 42, 72), geometry.margins());
        assertEquals(498, geometry.contentArea().width(), 0.001);
        assertEquals(660, geometry.contentArea().height(), 0.001);
    }

    @Test
    void awtHardwareMarginsFollowPhysicalOrientationAndAreNotAddedTwice() {
        Paper paper = new Paper();
        paper.setSize(612, 792);
        paper.setImageableArea(18, 24, 564, 732);
        PageFormat format = new PageFormat();
        format.setPaper(paper);
        format.setOrientation(PageFormat.PORTRAIT);
        assertEquals(new PrintMargins(24, 36, 18, 30), PrintGeometry.imageableMargins(format));
        format.setOrientation(PageFormat.LANDSCAPE);
        assertEquals(new PrintMargins(18, 30, 36, 24), PrintGeometry.imageableMargins(format));
        PrintGeometry geometry = PrintGeometry.resolve(format.getWidth(), format.getHeight(),
                PrintMargins.NORMAL, PrintGeometry.imageableMargins(format));
        assertEquals(648, geometry.contentArea().width(), 0.001);
        assertEquals(468, geometry.contentArea().height(), 0.001);
        assertTrue(geometry.fits(format));
        PageFormat full = PrintGeometry.fullSheetRequest(format, false);
        assertEquals(612, full.getImageableWidth(), 0.001);
        assertEquals(792, full.getImageableHeight(), 0.001);
        assertEquals(PageFormat.LANDSCAPE, format.getOrientation());
        assertFalse(geometry.fits(full), "A changed orientation invalidates preview geometry.");
        Paper smaller = format.getPaper();
        smaller.setImageableArea(90, 90, 432, 612);
        format.setPaper(smaller);
        assertFalse(geometry.fits(format));
    }

    @Test
    void impossibleAndInvalidMarginsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> new PrintMargins(-1, 0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new PrintMargins(0, Double.NaN, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> PrintMargins.fromInches(0, 0, Double.MAX_VALUE, 0));
        assertThrows(IllegalArgumentException.class, () -> PrintGeometry.resolve(612, 792,
                PrintMargins.uniformInches(4), new PrintMargins(0, 0, 0, 0)));
    }
}
