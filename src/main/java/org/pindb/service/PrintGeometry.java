package org.pindb.service;

import org.pindb.model.PrintMargins;

import java.awt.print.PageFormat;
import java.awt.print.Paper;

/** An oriented physical sheet and its effective content rectangle, in points. */
record PrintGeometry(double paperWidth, double paperHeight, PrintMargins margins) {
    // Reject impractical rectangles instead of allowing pagination to overflow.
    static final double MIN_CONTENT_WIDTH = 216.0;
    static final double MIN_CONTENT_HEIGHT = 216.0;
    private static final double TOLERANCE = 0.01;

    PrintGeometry {
        if (!Double.isFinite(paperWidth) || !Double.isFinite(paperHeight)
                || paperWidth - margins.left() - margins.right() < MIN_CONTENT_WIDTH
                || paperHeight - margins.top() - margins.bottom() < MIN_CONTENT_HEIGHT) {
            throw new IllegalArgumentException(
                    "These margins leave too little space for the report. Reduce the margins or select a larger paper size.");
        }
    }

    static PrintGeometry resolve(double paperWidth, double paperHeight,
                                 PrintMargins requested, PrintMargins hardwareMinimum) {
        return new PrintGeometry(paperWidth, paperHeight, requested.atLeast(hardwareMinimum));
    }

    static PrintMargins imageableMargins(PageFormat format) {
        return new PrintMargins(Math.max(0, format.getImageableY()),
                Math.max(0, format.getHeight() - format.getImageableY() - format.getImageableHeight()),
                Math.max(0, format.getImageableX()),
                Math.max(0, format.getWidth() - format.getImageableX() - format.getImageableWidth()));
    }

    /** Request the full sheet, then let the selected printer validate its hardware minimums. */
    static PageFormat fullSheetRequest(PageFormat selected, boolean landscape) {
        PageFormat format = (PageFormat) selected.clone();
        Paper paper = format.getPaper();
        paper.setImageableArea(0, 0, paper.getWidth(), paper.getHeight());
        format.setPaper(paper);
        format.setOrientation(landscape ? PageFormat.LANDSCAPE : PageFormat.PORTRAIT);
        return format;
    }

    PrintService.PrintArea contentArea() {
        return new PrintService.PrintArea(paperWidth - margins.left() - margins.right(),
                paperHeight - margins.top() - margins.bottom());
    }

    boolean fits(PageFormat format) {
        return Math.abs(format.getWidth() - paperWidth) <= TOLERANCE
                && Math.abs(format.getHeight() - paperHeight) <= TOLERANCE
                && covers(margins, imageableMargins(format));
    }

    static boolean covers(PrintMargins applied, PrintMargins minimum) {
        return applied.top() + TOLERANCE >= minimum.top()
                && applied.bottom() + TOLERANCE >= minimum.bottom()
                && applied.left() + TOLERANCE >= minimum.left()
                && applied.right() + TOLERANCE >= minimum.right();
    }
}
