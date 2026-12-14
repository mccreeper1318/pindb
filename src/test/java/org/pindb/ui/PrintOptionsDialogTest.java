package org.pindb.ui;

import org.junit.jupiter.api.Test;
import org.pindb.model.FieldDefinition;
import org.pindb.model.FieldType;
import org.pindb.model.PrintArrangement;
import org.pindb.model.PrintOptions;
import org.pindb.model.SummaryType;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PrintOptionsDialogTest {
    @Test
    void returningToPrintSettingsKeepsConfiguredFieldOrder() {
        FieldDefinition first = field(1, "First", 0);
        FieldDefinition second = field(2, "Second", 1);
        FieldDefinition third = field(3, "Third", 2);
        List<FieldDefinition> databaseOrder = List.of(first, second, third);

        PrintOptions previous = new PrintOptions(
                PrintArrangement.COLUMNS,
                false,
                true,
                true,
                true,
                true,
                false,
                List.of(third.id(), first.id()));

        List<FieldDefinition> dialogOrder = PrintOptionsDialog.printFieldOrder(databaseOrder, previous);

        assertEquals(List.of("Third", "First", "Second"),
                dialogOrder.stream().map(FieldDefinition::name).toList());
        assertEquals(List.of("First", "Second", "Third"),
                databaseOrder.stream().map(FieldDefinition::name).toList());
    }

    @Test
    void relativeWidthControlsClampInvalidUiValues() {
        assertEquals(1, PrintOptionsDialog.clampWidthWeight(0));
        assertEquals(1, PrintOptionsDialog.clampWidthWeight(1));
        assertEquals(5, PrintOptionsDialog.clampWidthWeight(5));
        assertEquals(10, PrintOptionsDialog.clampWidthWeight(10));
        assertEquals(10, PrintOptionsDialog.clampWidthWeight(99));
    }

    @Test
    void optionalReportTitleUsesDatabaseNameWhenBlankAndRespectsHeaderVisibility() {
        for (String title : java.util.Arrays.asList(null, "", "   ")) {
            PrintOptions options = new PrintOptions(PrintArrangement.COLUMNS, false, true, true,
                    true, true, false, List.of(1L), java.util.Map.of(), title);
            assertEquals("", options.reportTitle());
            assertEquals("Household Inventory", options.effectiveReportTitle("Household Inventory"));
        }
        PrintOptions custom = new PrintOptions(PrintArrangement.COLUMNS, false, true, true,
                true, true, false, List.of(1L), java.util.Map.of(), "  Living Room Electronics  ");
        assertEquals("Living Room Electronics", custom.reportTitle());
        assertEquals("Living Room Electronics", custom.effectiveReportTitle("Household Inventory"));
        PrintOptions hidden = new PrintOptions(PrintArrangement.COLUMNS, false, false, true,
                true, true, false, List.of(1L), java.util.Map.of(), custom.reportTitle());
        assertEquals("", hidden.effectiveReportTitle("Household Inventory"));
        assertEquals(custom.reportTitle(), hidden.reportTitle());
        PrintOptions legacy = new PrintOptions(PrintArrangement.COLUMNS, false, true, true,
                true, true, false, List.of(1L), java.util.Map.of());
        assertEquals("", legacy.reportTitle());
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
                () -> new PrintOptions(PrintArrangement.COLUMNS, false, true, true, true, true,
                        false, List.of(1L), java.util.Map.of(),
                        "A".repeat(PrintOptions.MAX_REPORT_TITLE_LENGTH + 1)));
    }

    private static FieldDefinition field(long id, String name, int position) {
        return new FieldDefinition(id, name, FieldType.TEXT, position,
                false, "", "", "", false, null, List.of(), SummaryType.NONE);
    }
}
