package org.pindb.model;

import java.util.List;
import java.util.Map;

public record PrintOptions(
        PrintArrangement arrangement,
        boolean landscape,
        boolean showDatabaseName,
        boolean showPrintDate,
        boolean showPageNumbers,
        boolean repeatHeadings,
        boolean includeSummaries,
        List<Long> fieldIds,
        Map<Long, Double> columnWidthWeights,
        String reportTitle,
        PrintMargins margins,
        Long groupFieldId,
        boolean includeGroupSummaries
) {
    public static final int MAX_REPORT_TITLE_LENGTH = 160;

    public PrintOptions {
        margins = margins == null ? PrintMargins.DEFAULT : margins;
        includeGroupSummaries = groupFieldId != null && includeGroupSummaries;
        reportTitle = reportTitle == null ? "" : reportTitle.strip();
        if (reportTitle.length() > MAX_REPORT_TITLE_LENGTH) {
            throw new IllegalArgumentException("Report title must be at most " + MAX_REPORT_TITLE_LENGTH + " characters.");
        }
        fieldIds = List.copyOf(fieldIds);
        columnWidthWeights = Map.copyOf(columnWidthWeights == null ? Map.of() : columnWidthWeights);
        for (Map.Entry<Long, Double> entry : columnWidthWeights.entrySet()) {
            Double weight = entry.getValue();
            if (entry.getKey() == null || weight == null || !Double.isFinite(weight) || weight <= 0) {
                throw new IllegalArgumentException("Print column width weights must be finite and greater than zero.");
            }
        }
    }

    public PrintOptions(
            PrintArrangement arrangement,
            boolean landscape,
            boolean showDatabaseName,
            boolean showPrintDate,
            boolean showPageNumbers,
            boolean repeatHeadings,
            boolean includeSummaries,
            List<Long> fieldIds
    ) {
        this(arrangement, landscape, showDatabaseName, showPrintDate, showPageNumbers,
                repeatHeadings, includeSummaries, fieldIds, Map.of());
    }

    // Keep callers that do not specify a custom title compatible.
    public PrintOptions(
            PrintArrangement arrangement,
            boolean landscape,
            boolean showDatabaseName,
            boolean showPrintDate,
            boolean showPageNumbers,
            boolean repeatHeadings,
            boolean includeSummaries,
            List<Long> fieldIds,
            Map<Long, Double> columnWidthWeights
    ) {
        this(arrangement, landscape, showDatabaseName, showPrintDate, showPageNumbers,
                repeatHeadings, includeSummaries, fieldIds, columnWidthWeights, "");
    }

    // Preserve callers that specify a title but not margins.
    public PrintOptions(
            PrintArrangement arrangement,
            boolean landscape,
            boolean showDatabaseName,
            boolean showPrintDate,
            boolean showPageNumbers,
            boolean repeatHeadings,
            boolean includeSummaries,
            List<Long> fieldIds,
            Map<Long, Double> columnWidthWeights,
            String reportTitle
    ) {
        this(arrangement, landscape, showDatabaseName, showPrintDate, showPageNumbers,
                repeatHeadings, includeSummaries, fieldIds, columnWidthWeights, reportTitle, PrintMargins.DEFAULT);
    }

    // Existing callers remain ungrouped unless they explicitly opt in.
    public PrintOptions(
            PrintArrangement arrangement,
            boolean landscape,
            boolean showDatabaseName,
            boolean showPrintDate,
            boolean showPageNumbers,
            boolean repeatHeadings,
            boolean includeSummaries,
            List<Long> fieldIds,
            Map<Long, Double> columnWidthWeights,
            String reportTitle,
            PrintMargins margins
    ) {
        this(arrangement, landscape, showDatabaseName, showPrintDate, showPageNumbers,
                repeatHeadings, includeSummaries, fieldIds, columnWidthWeights, reportTitle,
                margins, null, false);
    }

    /** Resolves the displayed title without changing the database name. */
    public String effectiveReportTitle(String databaseName) {
        if (!showDatabaseName) {
            return "";
        }
        return reportTitle.isBlank() ? databaseName : reportTitle;
    }

    public double columnWidthWeight(long fieldId) {
        return columnWidthWeights.getOrDefault(fieldId, 1.0);
    }
}
