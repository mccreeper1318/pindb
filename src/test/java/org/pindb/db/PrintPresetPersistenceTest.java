package org.pindb.db;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.pindb.model.DatabaseView;
import org.pindb.model.FieldDefinition;
import org.pindb.model.FieldType;
import org.pindb.model.PrintArrangement;
import org.pindb.model.PrintMargins;
import org.pindb.model.PrintOptions;
import org.pindb.model.SummaryType;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class PrintPresetPersistenceTest {
    @TempDir
    Path directory;

    @Test
    void presetsRoundTripInTheirOwnDatabaseAndSnapshots() {
        Path path = directory.resolve("inventory.pindb");
        PrintOptions report;
        try (var db = create(path); var other = create(directory.resolve("other.pindb"))) {
            assertTrue(db.printPresetNames().isEmpty());
            report = grouped(db.fields());
            assertEquals("By room", db.createPrintPreset(" By room ", report));
            assertTrue(other.printPresetNames().isEmpty());
            assertThrows(DatabaseException.class, () -> other.loadPrintPreset("By room"));
            assertEquals("COLUMNS", db.getMeta("print_layout", ""));
            assertEquals("LANDSCAPE", db.getMeta("print_orientation", ""));
        }
        try (var db = DatabaseService.open(path)) {
            assertEquals(List.of("By room"), db.printPresetNames());
            assertEquals(report, db.loadPrintPreset("By room").options());
            assertTrue(db.loadPrintPreset("By room").warnings().isEmpty());
            db.createSnapshot("Before editing presets");
            long snapshot = db.backupSnapshots().getFirst().id();

            db.renamePrintPreset("By room", "Stock");
            assertEquals(report, db.loadPrintPreset("Stock").options());
            var simple = new PrintOptions(PrintArrangement.COLUMNS, true, false, true, true, true,
                    false, List.of(report.fieldIds().getFirst()), Map.of(report.fieldIds().getFirst(), 1.0));
            db.updatePrintPreset("Stock", simple);
            assertEquals(simple, db.loadPrintPreset("Stock").options());
            db.deletePrintPreset("Stock");
            assertTrue(db.printPresetNames().isEmpty());
            assertThrows(DatabaseException.class, () -> db.updatePrintPreset("Stock", simple));
            db.restoreSnapshot(snapshot);
            assertEquals(report, db.loadPrintPreset("By room").options());
        }
    }

    @Test
    void rejectsBlankDuplicateAndOverlongNamesWithoutOverwritingPresets() {
        try (var db = create(directory.resolve("names.pindb"))) {
            var report = grouped(db.fields());
            db.createPrintPreset("Room", report);
            for (String bad : List.of("", "   ", " room ", "ROOM", "a".repeat(121), "a\nb")) {
                assertThrows(DatabaseException.class, () -> db.createPrintPreset(bad, report));
            }
            db.createPrintPreset("Price", report);
            assertThrows(DatabaseException.class, () -> db.renamePrintPreset("Price", "room"));
            db.renamePrintPreset("Room", "ROOM");
            assertEquals(List.of("Price", "ROOM"), db.printPresetNames());
            assertEquals(report, db.loadPrintPreset("Price").options());
        }
    }

    @Test
    void matchesRenamedFieldsByIdAndRepairsMissingColumnsAndIncompatibleGroupingOnlyOnUpdate() {
        try (var db = create(directory.resolve("fields.pindb"))) {
            var fields = db.fields();
            var report = grouped(fields);
            db.createPrintPreset("Stock", report);
            var item = fields.getFirst();
            item.setName("Product");
            db.updateField(item);
            assertEquals(report, db.loadPrintPreset("Stock").options());
            assertTrue(db.loadPrintPreset("Stock").warnings().isEmpty());

            var room = fields.get(1);
            room.setType(FieldType.DOCUMENT);
            db.updateField(room);
            db.deleteField(fields.getLast().id());
            item.setType(FieldType.MULTILINE_TEXT);
            db.updateField(item);
            String original = db.getMeta("print_preset:Stock", "");
            var loaded = db.loadPrintPreset("Stock");
            assertEquals(3, loaded.warnings().size());
            assertEquals(List.of(item.id()), loaded.options().fieldIds());
            assertEquals(Map.of(item.id(), 2.0), loaded.options().columnWidthWeights());
            assertNull(loaded.options().groupFieldId());
            assertFalse(loaded.options().includeGroupSummaries());
            assertEquals(original, db.getMeta("print_preset:Stock", ""));
            db.updatePrintPreset("Stock", loaded.options());
            assertTrue(db.loadPrintPreset("Stock").warnings().isEmpty());

            db.deleteField(item.id());
            var empty = db.loadPrintPreset("Stock");
            assertTrue(empty.options().fieldIds().isEmpty());
            assertFalse(empty.warnings().isEmpty());
            assertThrows(DatabaseException.class, () -> db.updatePrintPreset("Stock", empty.options()));
            db.deletePrintPreset("Stock");
            assertTrue(db.integrityCheck());
        }
    }

    @Test
    void damagedPresetsRemainReplaceableAndDoNotBlockOpeningOrOtherPresets() {
        Path file = directory.resolve("damaged.pindb");
        try (var db = create(file)) {
            db.createPrintPreset("Valid", grouped(db.fields()));
            db.setMeta("print_preset:Damaged", "{");
            db.setMeta("print_preset:Unknown", "{\"version\":42}");
        }
        try (var db = DatabaseService.open(file)) {
            var report = grouped(db.fields());
            assertEquals(List.of("Damaged", "Unknown", "Valid"), db.printPresetNames());
            assertThrows(DatabaseException.class, () -> db.loadPrintPreset("Damaged"));
            assertThrows(DatabaseException.class, () -> db.loadPrintPreset("Unknown"));
            db.renamePrintPreset("Damaged", "Recovered");
            db.updatePrintPreset("Recovered", report);
            db.deletePrintPreset("Unknown");
            assertEquals(report, db.loadPrintPreset("Recovered").options());
            assertEquals(report, db.loadPrintPreset("Valid").options());
        }
    }

    private static PrintOptions grouped(List<FieldDefinition> fields) {
        long price = fields.getLast().id();
        long item = fields.getFirst().id();
        return new PrintOptions(PrintArrangement.ROWS, false, true, false, false, false, true,
                List.of(price, item), Map.of(price, 7.0, item, 2.0), "Inventory \"2026\"",
                PrintMargins.fromInches(0.5, 1.25, 0.75, 1), fields.get(1).id(), true);
    }

    private static DatabaseService create(Path file) {
        return DatabaseService.create(file, "Inventory", "",
                List.of(field("Item", FieldType.TEXT), field("Room", FieldType.TEXT),
                        field("Price", FieldType.CURRENCY)), DatabaseView.TABLE, 10);
    }

    private static FieldDefinition field(String name, FieldType type) {
        return new FieldDefinition(0, name, type, 0, false, "", "", "", false,
                null, List.of(), SummaryType.NONE);
    }
}
