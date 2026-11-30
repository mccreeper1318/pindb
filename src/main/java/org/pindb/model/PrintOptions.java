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
        Map<Long, Double> columnWidthWeights
) {
    public PrintOptions {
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

    public double columnWidthWeight(long fieldId) {
        return columnWidthWeights.getOrDefault(fieldId, 1.0);
    }
}
