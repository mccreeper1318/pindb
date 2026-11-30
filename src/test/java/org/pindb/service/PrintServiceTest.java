package org.pindb.service;

import org.junit.jupiter.api.Test;
import org.pindb.model.FieldDefinition;
import org.pindb.model.FieldType;
import org.pindb.model.RecordData;
import org.pindb.model.SummaryType;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PrintServiceTest {
    @Test
    void summariesUseOnlyTheRecordsBeingPrinted() {
        FieldDefinition amount = new FieldDefinition(1, "Amount", FieldType.CURRENCY, 0,
                false, "", "", "", false, null, List.of(), SummaryType.SUM);
        FieldDefinition note = new FieldDefinition(2, "Note", FieldType.TEXT, 1,
                false, "", "", "", false, null, List.of(), SummaryType.COUNT);

        RecordData first = record(1, Map.of(1L, "50", 2L, "First"));
        RecordData second = record(2, Map.of(1L, "25", 2L, "Second"));

        Map<FieldDefinition, String> summaries = PrintService.summaries(
                List.of(amount, note), List.of(first));

        assertEquals("$50.00", summaries.get(amount));
        assertEquals("1", summaries.get(note));
        assertEquals(2, PrintService.summaries(List.of(amount, note), List.of(first, second)).size());
        assertEquals("$75.00", PrintService.summaries(List.of(amount), List.of(first, second)).get(amount));
    }

    @Test
    void selectedPrintFieldsFollowConfiguredOrderWithoutChangingDatabaseFields() {
        FieldDefinition first = new FieldDefinition(1, "First", FieldType.TEXT, 0,
                false, "", "", "", false, null, List.of(), SummaryType.NONE);
        FieldDefinition second = new FieldDefinition(2, "Second", FieldType.TEXT, 1,
                false, "", "", "", false, null, List.of(), SummaryType.NONE);
        FieldDefinition third = new FieldDefinition(3, "Third", FieldType.TEXT, 2,
                false, "", "", "", false, null, List.of(), SummaryType.NONE);
        List<FieldDefinition> databaseFields = List.of(first, second, third);

        List<FieldDefinition> printFields = PrintService.selectedFields(
                databaseFields, List.of(third.id(), first.id()));

        assertEquals(List.of("Third", "First"),
                printFields.stream().map(FieldDefinition::name).toList());
        assertEquals(List.of("First", "Second", "Third"),
                databaseFields.stream().map(FieldDefinition::name).toList());
        assertEquals(List.of(0, 1, 2),
                databaseFields.stream().map(FieldDefinition::position).toList());
    }

    @Test
    void proportionalColumnWidthsFillPrintableAreaWithoutOverflow() {
        FieldDefinition first = new FieldDefinition(1, "First", FieldType.TEXT, 0,
                false, "", "", "", false, null, List.of(), SummaryType.NONE);
        FieldDefinition wide = new FieldDefinition(2, "Wide", FieldType.TEXT, 1,
                false, "", "", "", false, null, List.of(), SummaryType.NONE);
        FieldDefinition third = new FieldDefinition(3, "Third", FieldType.TEXT, 2,
                false, "", "", "", false, null, List.of(), SummaryType.NONE);

        List<Double> widths = PrintService.printableColumnWidths(
                new PrintService.PrintArea(600, 800),
                List.of(first, wide, third),
                Map.of(first.id(), 1.0, wide.id(), 3.0, third.id(), 1.0));

        assertEquals(592.0, widths.stream().mapToDouble(Double::doubleValue).sum(), 0.001);
        assertEquals(widths.get(0), widths.get(2), 0.001);
        assertEquals(widths.get(0) * 3, widths.get(1), 0.001);
    }

    @Test
    void extremeColumnWeightsKeepNarrowColumnsUsableAndInsidePage() {
        FieldDefinition first = new FieldDefinition(1, "First", FieldType.TEXT, 0,
                false, "", "", "", false, null, List.of(), SummaryType.NONE);
        FieldDefinition wide = new FieldDefinition(2, "Wide", FieldType.TEXT, 1,
                false, "", "", "", false, null, List.of(), SummaryType.NONE);
        FieldDefinition third = new FieldDefinition(3, "Third", FieldType.TEXT, 2,
                false, "", "", "", false, null, List.of(), SummaryType.NONE);

        List<Double> widths = PrintService.printableColumnWidths(
                new PrintService.PrintArea(200, 800),
                List.of(first, wide, third),
                Map.of(first.id(), 1.0, wide.id(), 10.0, third.id(), 1.0));

        assertEquals(192.0, widths.stream().mapToDouble(Double::doubleValue).sum(), 0.001);
        assertTrue(widths.get(0) >= 40.0);
        assertTrue(widths.get(2) >= 40.0);
        assertTrue(widths.get(1) > widths.get(0));
    }

    private static RecordData record(long id, Map<Long, String> values) {
        LocalDateTime now = LocalDateTime.of(2026, 7, 27, 12, 0);
        return new RecordData(id, now, now, null, new LinkedHashMap<>(values));
    }
}
