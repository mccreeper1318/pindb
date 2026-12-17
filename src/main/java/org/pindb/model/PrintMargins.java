package org.pindb.model;

/** Physical margins, measured in points (72 points = one inch), in page orientation. */
public record PrintMargins(double top, double bottom, double left, double right) {
    public static final double POINTS_PER_INCH = 72.0;
    public static final PrintMargins NARROW = uniformInches(0.5);
    public static final PrintMargins NORMAL = uniformInches(1.0);
    public static final PrintMargins WIDE = uniformInches(1.5);
    public static final PrintMargins DEFAULT = NARROW;

    public PrintMargins {
        for (double margin : new double[]{top, bottom, left, right}) {
            if (!Double.isFinite(margin) || margin < 0) {
                throw new IllegalArgumentException("Page margins must be finite and non-negative.");
            }
        }
    }

    public static PrintMargins uniformInches(double inches) {
        return fromInches(inches, inches, inches, inches);
    }

    public static PrintMargins fromInches(double top, double bottom, double left, double right) {
        return new PrintMargins(top * POINTS_PER_INCH, bottom * POINTS_PER_INCH,
                left * POINTS_PER_INCH, right * POINTS_PER_INCH);
    }

    public PrintMargins atLeast(PrintMargins minimum) {
        return new PrintMargins(Math.max(top, minimum.top), Math.max(bottom, minimum.bottom),
                Math.max(left, minimum.left), Math.max(right, minimum.right));
    }
}
