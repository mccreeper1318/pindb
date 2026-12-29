package org.pindb.service;

import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.Button;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.pindb.model.DatabaseInfo;
import org.pindb.model.DatabaseView;
import org.pindb.model.FieldDefinition;
import org.pindb.model.FieldType;
import org.pindb.model.PrintArrangement;
import org.pindb.model.PrintOptions;
import org.pindb.model.PrintMargins;
import org.pindb.model.RecordData;
import org.pindb.model.SummaryType;
import org.pindb.ui.PrintPreviewDialog;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@EnabledIfEnvironmentVariable(named = "PINDB_RUN_JAVAFX_TESTS", matches = "true")
class PrintServiceUiTest {

    @BeforeAll
    static void startJavaFx() throws Exception {
        CountDownLatch started = new CountDownLatch(1);
        Runnable initialize = () -> {
            // Individual layout tests close their last Stage. Keep the toolkit
            // alive so subsequent tests can still submit work to the FX thread.
            Platform.setImplicitExit(false);
            started.countDown();
        };
        try {
            Platform.startup(initialize);
        } catch (IllegalStateException alreadyStarted) {
            Platform.runLater(initialize);
        }
        assertTrue(started.await(10, TimeUnit.SECONDS), "JavaFX toolkit did not start.");
    }

    @AfterAll
    static void stopJavaFx() {
        Platform.exit();
    }

    @Test
    void wrappedTableCellsShareTallestRowHeightAndExplicitBorders() throws Exception {
        runOnFxThread(() -> {
            FieldDefinition notes = field(1, "Notes", FieldType.MULTILINE_TEXT, 0);
            FieldDefinition email = field(2, "Email", FieldType.TEXT, 1);
            GridPane grid = PrintService.tableGrid(List.of(notes, email), 150);

            Label wrapped = PrintService.tableCell(
                    "This is a deliberately long notes value that wraps across several lines "
                            + "so the printable table row must become much taller than a short neighboring value.",
                    false);
            Label shortValue = PrintService.tableCell("user@example.com", false);
            grid.add(wrapped, 0, 0);
            grid.add(shortValue, 1, 0);

            StackPane root = new StackPane(grid);
            Scene scene = new Scene(root, 320, 260);
            Stage stage = new Stage();
            try {
                stage.setScene(scene);
                stage.show();
                root.applyCss();
                root.layout();

                assertFalse(grid.isGridLinesVisible(),
                        "Printable tables should not depend on GridPane debug grid lines.");
                assertTrue(wrapped.getHeight() > 40,
                        "The long value should produce a wrapped, expanded row.");
                assertEquals(wrapped.getHeight(), shortValue.getHeight(), 0.5,
                        "Every cell must fill the tallest wrapped cell's resolved row height.");
                assertTrue(wrapped.getStyle().contains("-fx-border-width: 0 1 1 0;"));
                assertTrue(shortValue.getStyle().contains("-fx-border-width: 0 1 1 0;"));
            } finally {
                stage.close();
            }
        });
    }

    @Test
    void mixedCustomWidthsKeepWrappedRowsAndBordersAligned() throws Exception {
        runOnFxThread(() -> {
            FieldDefinition notes = field(1, "Notes", FieldType.MULTILINE_TEXT, 0);
            FieldDefinition email = field(2, "Email", FieldType.TEXT, 1);
            GridPane grid = PrintService.tableGrid(List.of(notes, email), List.of(90.0, 210.0));

            Label wrapped = PrintService.tableCell(
                    "This deliberately long value should wrap several times inside the narrow custom column.",
                    false);
            Label shortValue = PrintService.tableCell("user@example.com", false);
            grid.add(wrapped, 0, 0);
            grid.add(shortValue, 1, 0);

            StackPane root = new StackPane(grid);
            Scene scene = new Scene(root, 320, 260);
            Stage stage = new Stage();
            try {
                stage.setScene(scene);
                stage.show();
                root.applyCss();
                root.layout();

                assertEquals(90.0, grid.getColumnConstraints().get(0).getPrefWidth(), 0.001);
                assertEquals(210.0, grid.getColumnConstraints().get(1).getPrefWidth(), 0.001);
                assertEquals(300.0, grid.getPrefWidth(), 0.001);
                assertTrue(wrapped.getHeight() > 40);
                assertEquals(wrapped.getHeight(), shortValue.getHeight(), 0.5);
                assertTrue(wrapped.getStyle().contains("-fx-border-width: 0 1 1 0;"));
                assertTrue(shortValue.getStyle().contains("-fx-border-width: 0 1 1 0;"));
            } finally {
                stage.close();
            }
        });
    }

    @Test
    void configuredWidthWeightsReachGeneratedPreviewAndPrintPages() throws Exception {
        runOnFxThread(() -> {
            FieldDefinition narrow = field(1, "Code", FieldType.TEXT, 0);
            FieldDefinition wide = field(2, "Description", FieldType.TEXT, 1);
            LocalDateTime now = LocalDateTime.of(2026, 11, 30, 16, 0);
            RecordData record = new RecordData(1, now, now, null,
                    new LinkedHashMap<>(Map.of(1L, "A1", 2L, "A longer description")));

            PrintOptions options = new PrintOptions(
                    PrintArrangement.COLUMNS,
                    false,
                    false,
                    false,
                    false,
                    true,
                    false,
                    List.of(narrow.id(), wide.id()),
                    Map.of(narrow.id(), 1.0, wide.id(), 3.0));
            DatabaseInfo info = new DatabaseInfo(
                    Path.of("widths.pindb"), "Widths", "", 1,
                    DatabaseView.TABLE, false, 10);

            List<Node> pages = PrintService.printablePages(
                    info, List.of(narrow, wide), List.of(record), options,
                    new PrintService.PrintArea(600, 700));

            GridPane body = (GridPane) ((BorderPane) pages.getFirst()).getCenter();
            double narrowWidth = body.getColumnConstraints().get(0).getPrefWidth();
            double wideWidth = body.getColumnConstraints().get(1).getPrefWidth();

            assertEquals(592.0, narrowWidth + wideWidth, 0.001);
            assertEquals(narrowWidth * 3, wideWidth, 0.001);
        });
    }

    @Test
    void generatedPreviewPagesUseTheSamePrintConfigurationAsFinalOutput() throws Exception {
        runOnFxThread(() -> {
            FieldDefinition name = field(1, "Name", FieldType.TEXT, 0);
            FieldDefinition hidden = field(2, "Internal Notes", FieldType.TEXT, 1);
            LocalDateTime now = LocalDateTime.of(2026, 11, 24, 8, 0);
            RecordData record = new RecordData(1, now, now, null,
                    new LinkedHashMap<>(Map.of(1L, "Example Entry", 2L, "Do not print")));

            PrintOptions options = new PrintOptions(
                    PrintArrangement.COLUMNS,
                    false,
                    true,
                    false,
                    true,
                    true,
                    false,
                    List.of(name.id()));
            DatabaseInfo info = new DatabaseInfo(
                    Path.of("preview.pindb"), "Preview Database", "", 1,
                    DatabaseView.TABLE, false, 10);

            List<Node> pages = PrintService.printablePages(
                    info, List.of(name, hidden), List.of(record), options,
                    new PrintService.PrintArea(520, 700));

            assertEquals(1, pages.size());
            BorderPane page = (BorderPane) pages.getFirst();
            HBox header = (HBox) page.getTop();
            GridPane body = (GridPane) page.getCenter();
            Label footer = (Label) page.getBottom();

            List<String> headerText = header.getChildren().stream()
                    .filter(Label.class::isInstance)
                    .map(Label.class::cast)
                    .map(Label::getText)
                    .toList();
            List<String> bodyText = body.getChildren().stream()
                    .filter(Label.class::isInstance)
                    .map(Label.class::cast)
                    .map(Label::getText)
                    .toList();

            assertTrue(headerText.contains("Preview Database"));
            assertFalse(headerText.stream().anyMatch(text -> text.startsWith("Printed ")));
            assertEquals("Page 1 of 1", footer.getText());
            assertTrue(bodyText.contains("Name"));
            assertTrue(bodyText.contains("Example Entry"));
            assertFalse(bodyText.contains("Internal Notes"));
            assertFalse(bodyText.contains("Do not print"));
        });
    }

    @Test
    void previewNavigationAndResizeCannotMovePrintablePages() throws Exception {
        runOnFxThread(() -> {
            FieldDefinition code = field(1, "Code", FieldType.TEXT, 0);
            FieldDefinition notes = field(2, "Description", FieldType.TEXT, 1);
            FieldDefinition amount = new FieldDefinition(3, "Amount", FieldType.CURRENCY, 2,
                    false, "", "", "", false, null, List.of(), SummaryType.SUM);
            List<FieldDefinition> fields = List.of(code, notes, amount);
            LocalDateTime now = LocalDateTime.of(2026, 11, 30, 12, 0);
            List<RecordData> records = new ArrayList<>();
            for (int i = 0; i < 40; i++) {
                records.add(new RecordData(i + 1, now, now, null, new LinkedHashMap<>(
                        Map.of(1L, "A" + i, 2L, "Example", 3L, "12.50"))));
            }
            DatabaseInfo info = new DatabaseInfo(Path.of("origin.pindb"), "Origin test", "", 1,
                    DatabaseView.TABLE, false, 10);
            for (boolean landscape : List.of(false, true)) {
                PrintService.PrintArea area = landscape
                        ? new PrintService.PrintArea(684, 504) : new PrintService.PrintArea(504, 684);
                for (Map<Long, Double> weights : List.of(Map.<Long, Double>of(),
                        Map.of(1L, 1.0, 2L, 3.0, 3L, 2.0))) {
                    PrintOptions options = new PrintOptions(PrintArrangement.COLUMNS,
                            landscape, true, true, true, true, true,
                            List.of(1L, 2L, 3L), weights);
                    List<Node> pages = PrintService.printablePages(info, fields, records, options, area);
                    assertTrue(pages.size() >= 3, "Need multiple record pages and a summary page.");
                    BorderPane summary = (BorderPane) pages.getLast();
                    assertTrue(summary.getCenter() instanceof javafx.scene.layout.VBox);
                    PrintPreviewDialog preview = PrintService.previewDialog(null, info.name(), pages, area);
                    AtomicReference<Throwable> previewFailure = new AtomicReference<>();
                    Platform.runLater(() -> {
                        Stage stage = (Stage) Window.getWindows().stream()
                                .filter(window -> window instanceof Stage candidate
                                        && candidate.getTitle().equals("Print Preview — " + info.name()))
                                .findFirst().orElseThrow();
                        try {
                            stage.getScene().getRoot().applyCss();
                            stage.getScene().getRoot().layout();
                            ImageView image = (ImageView) stage.getScene().getRoot().lookup(".image-view");
                            assertEquals(area.width() * 2, image.getImage().getWidth(), 0.01);
                            assertEquals(area.height() * 2, image.getImage().getHeight(), 0.01);
                            stage.setWidth(1100);
                            stage.setHeight(850);
                            // Visit the second page and the final summary, and return.
                            button(stage, "Next").fire();
                            for (int i = 2; i < pages.size(); i++) {
                                button(stage, "Next").fire();
                            }
                            button(stage, "Previous").fire();
                            for (Node page : pages) {
                                assertNull(page.getParent(), "Preview must never attach a printable node.");
                                assertNull(page.getScene());
                                assertEquals(0, page.getLayoutX(), 0.001);
                                assertEquals(0, page.getLayoutY(), 0.001);
                            }
                            button(stage, "Print").fire();
                        } catch (Throwable error) {
                            previewFailure.set(error);
                            stage.close();
                        }
                    });
                    PrintPreviewDialog.Result result = preview.showAndWait();
                    if (previewFailure.get() != null) {
                        throw new AssertionError("Preview navigation failed", previewFailure.get());
                    }
                    assertEquals(PrintPreviewDialog.Result.PRINT, result);

                    for (Node page : pages) {
                        PrintService.withPageLayout(page, area, printable -> {
                            assertEquals(0, printable.getBoundsInParent().getMinX(), 0.01);
                            assertEquals(0, printable.getBoundsInParent().getMinY(), 0.01);
                            assertEquals(area.width(), printable.getLayoutBounds().getWidth(), 0.01);
                            assertEquals(area.height(), printable.getLayoutBounds().getHeight(), 0.01);
                            BorderPane report = (BorderPane) printable;
                            assertTrue(report.getTop().getBoundsInParent().getMaxX() <= area.width() + 0.01);
                            assertTrue(report.getBottom().getBoundsInParent().getMaxY() <= area.height() + 0.01);
                            if (report.getCenter() instanceof GridPane grid) {
                                assertTrue(grid.getBoundsInParent().getMaxX() <= area.width() + 0.01);
                            }
                            return null;
                        });
                        assertNull(page.getParent());
                        assertNull(page.getScene());
                    }

                    // Fallback rendering must preserve the same page dimensions, including
                    // a page that previously had the centered-preview layout offset.
                    Node first = pages.getFirst();
                    first.relocate(186, 18);
                    java.awt.image.BufferedImage output = PrintService.renderFallbackPage(first, area);
                    assertEquals((int) (area.width() * 2), output.getWidth());
                    assertEquals((int) (area.height() * 2), output.getHeight());
                    assertEquals(0, first.getLayoutX(), 0.001);
                    assertEquals(0, first.getLayoutY(), 0.001);
                }
            }
        });
    }

    @Test
    void immediatePrintAndBackToSettingsLeaveUnvisitedPagesDetached() throws Exception {
        runOnFxThread(() -> {
            PrintService.PrintArea area = new PrintService.PrintArea(504, 684);
            List<Node> pages = new ArrayList<>();
            for (int i = 0; i < 3; i++) {
                BorderPane page = new BorderPane(new Label("Test page " + (i + 1)));
                page.setMinSize(area.width(), area.height());
                page.setPrefSize(area.width(), area.height());
                page.setMaxSize(area.width(), area.height());
                page.setStyle("-fx-background-color: white;");
                pages.add(page);
            }
            for (String action : List.of("Back to Settings", "Print")) {
                PrintPreviewDialog preview = PrintService.previewDialog(null, "Immediate test", pages, area);
                Platform.runLater(() -> {
                    Stage stage = (Stage) Window.getWindows().stream()
                            .filter(window -> window instanceof Stage candidate
                                    && candidate.getTitle().equals("Print Preview — Immediate test"))
                            .findFirst().orElseThrow();
                    try {
                        button(stage, action).fire();
                    } finally {
                        if (stage.isShowing()) {
                            stage.close();
                        }
                    }
                });
                assertEquals(action.equals("Print") ? PrintPreviewDialog.Result.PRINT
                        : PrintPreviewDialog.Result.BACK_TO_SETTINGS, preview.showAndWait());
                for (Node page : pages) {
                    assertNull(page.getParent());
                    assertNull(page.getScene());
                    assertEquals(0, page.getLayoutX(), 0.001);
                    assertEquals(0, page.getLayoutY(), 0.001);
                }
                assertEquals(0, ((BorderPane) pages.getLast()).getWidth(), 0.001,
                        "Unvisited pages should not be rendered in the preview.");
            }
        });
    }

    @Test
    void fallbackSnapshotIncludesBothOppositePrintableCornersAfterOffset() throws Exception {
        runOnFxThread(() -> {
            PrintService.PrintArea area = new PrintService.PrintArea(504, 684);
            javafx.scene.layout.Pane page = new javafx.scene.layout.Pane();
            page.setStyle("-fx-background-color: white;");
            page.setPrefSize(area.width(), area.height());
            javafx.scene.shape.Rectangle first = new javafx.scene.shape.Rectangle(2, 2, 10, 10);
            first.setFill(javafx.scene.paint.Color.RED);
            javafx.scene.shape.Rectangle last = new javafx.scene.shape.Rectangle(
                    area.width() - 12, area.height() - 12, 10, 10);
            last.setFill(javafx.scene.paint.Color.BLUE);
            page.getChildren().addAll(first, last);
            page.relocate(186, 18);
            page.setTranslateX(9);
            page.setTranslateY(5);

            java.awt.image.BufferedImage rendered = PrintService.renderFallbackPage(page, area);
            assertEquals(1008, rendered.getWidth());
            assertEquals(1368, rendered.getHeight());
            assertEquals(0xffff0000, rendered.getRGB(12, 12), "Top-left content must not shift.");
            assertEquals(0xff0000ff, rendered.getRGB(994, 1354),
                    "Bottom-right content must not be clipped or shifted.");
            assertNull(page.getScene());
        });
    }

    @Test
    void customReportTitleIsSharedByAllPagesIncludingSummaryAndDoesNotClipDate() throws Exception {
        runOnFxThread(() -> {
            FieldDefinition amount = new FieldDefinition(1, "Amount", FieldType.CURRENCY, 0,
                    false, "", "", "", false, null, List.of(), SummaryType.SUM);
            DatabaseInfo info = new DatabaseInfo(Path.of("titles.pindb"), "Household Inventory", "", 1,
                    DatabaseView.TABLE, false, 10);
            LocalDateTime now = LocalDateTime.of(2026, 12, 14, 8, 0);
            List<RecordData> records = new ArrayList<>();
            for (int i = 0; i < 40; i++) {
                records.add(new RecordData(i + 1, now, now, null, new LinkedHashMap<>(Map.of(1L, "12.50"))));
            }
            String title = "2026 Home Insurance Inventory — electronics, appliances, furniture and other household items";
            for (PrintArrangement arrangement : PrintArrangement.values()) {
                for (boolean landscape : List.of(false, true)) {
                    PrintService.PrintArea area = landscape
                            ? new PrintService.PrintArea(684, 504) : new PrintService.PrintArea(504, 684);
                    PrintOptions options = new PrintOptions(arrangement, landscape, true, true, true,
                            true, true, List.of(1L), Map.of(), title);
                    List<Node> pages = PrintService.printablePages(info, List.of(amount), records, options, area);
                    assertTrue(pages.size() >= 3);
                    assertTrue(((BorderPane) pages.getLast()).getCenter() instanceof javafx.scene.layout.VBox);
                    for (Node page : pages) {
                        PrintService.withPageLayout(page, area, printable -> {
                            BorderPane report = (BorderPane) printable;
                            HBox header = (HBox) report.getTop();
                            Label titleLabel = (Label) header.getChildren().getFirst();
                            Label dateLabel = (Label) header.getChildren().getLast();
                            assertEquals(title, titleLabel.getText());
                            assertTrue(dateLabel.getText().startsWith("Printed "));
                            assertTrue(titleLabel.isWrapText());
                            assertTrue(titleLabel.getHeight() + 1 >= titleLabel.prefHeight(titleLabel.getWidth()));
                            assertTrue(titleLabel.getBoundsInParent().getMaxX()
                                    <= dateLabel.getBoundsInParent().getMinX() + 0.01);
                            assertTrue(header.getBoundsInParent().getMaxX() <= area.width() + 0.01);
                            assertTrue(header.getBoundsInParent().getMaxY()
                                    <= report.getCenter().getBoundsInParent().getMinY() + 0.01);
                            return null;
                        });
                    }
                    var preview = PrintService.snapshotPage(pages.getFirst(), area);
                    var fallback = PrintService.renderFallbackPage(pages.getFirst(), area);
                    assertEquals((int) preview.getWidth(), fallback.getWidth());
                    assertEquals((int) preview.getHeight(), fallback.getHeight());
                }
            }
            assertEquals("Household Inventory", info.name());
        });
    }

    @Test
    void loadingPrintPresetsRestoresTheFormAndKeepsChangesSeparateFromSavedSettings(
            @org.junit.jupiter.api.io.TempDir Path directory) throws Exception {
        runOnFxThread(() -> {
            var preferences = java.util.prefs.Preferences.userRoot().node("pindb-test/" + java.util.UUID.randomUUID());
            try (var database = org.pindb.db.DatabaseService.create(directory.resolve("presets.pindb"),
                    "Inventory", "", List.of(field(1, "Room", FieldType.TEXT, 0),
                    field(2, "Item", FieldType.TEXT, 1), field(3, "Cost", FieldType.CURRENCY, 2)),
                    DatabaseView.TABLE, 10)) {
                var fields = database.fields();
                long item = fields.get(1).id();
                long cost = fields.getLast().id();
                PrintOptions saved = new PrintOptions(PrintArrangement.ROWS, false, true, false, false, false,
                        false, List.of(cost, item), Map.of(cost, 2.0, item, 5.0), "By room",
                        PrintMargins.fromInches(0.3, 1, 0.5, 1.25), fields.getFirst().id(), true);
                database.createPrintPreset("Inventory", saved);
                database.setMeta("print_preset:Broken", "invalid");
                var dialog = new org.pindb.ui.PrintOptionsDialog(null,
                        new SettingsService(preferences, directory.resolve("notes.md")), database, fields);
                var pane = dialog.getDialogPane();
                var root = ((javafx.scene.control.ScrollPane) pane.getContent()).getContent();
                var names = (javafx.scene.control.ComboBox<String>) root.lookup("#print-preset");
                var load = (Button) root.lookup("#print-preset-load");
                var title = (javafx.scene.control.TextField) root.lookup("#custom-report-title");
                var next = (Button) pane.lookupButton(pane.getButtonTypes().getFirst());
                assertTrue(load.isDisabled());
                names.setValue("Inventory");
                load.fire();
                assertEquals("By room", title.getText());
                assertEquals("COLUMNS", database.getMeta("print_layout", ""));
                Platform.runLater(next::fire);
                assertEquals(saved, dialog.showAndWait().orElseThrow());

                // Back to Settings reopens this dialog. A failed load must leave the edits intact.
                dialog.show();
                try {
                    assertEquals("Inventory", names.getValue());
                    title.setText("One-off title");
                    names.setValue("Broken");
                    load.fire();
                    assertTrue(((Label) root.lookup("#print-preset-notice")).getText().contains("Update"));
                    assertEquals("One-off title", title.getText());
                    assertEquals(saved, database.loadPrintPreset("Inventory").options());
                    names.setValue("Inventory");
                    load.fire();
                    assertEquals("By room", title.getText());
                    assertEquals(saved, dialog.getResultConverter().call(pane.getButtonTypes().getFirst()));
                    ((Button) pane.lookupButton(javafx.scene.control.ButtonType.CANCEL)).fire();
                    assertNull(dialog.getResult());
                } finally {
                    dialog.close();
                }
            } finally {
                preferences.removeNode();
            }
        });
    }

    @Test
    void printSettingsRestoreTitleWithoutRenamingDatabase() throws Exception {
        runOnFxThread(() -> {
            Path directory = java.nio.file.Files.createTempDirectory("pindb-report-title-");
            Path databasePath = directory.resolve("inventory.pindb");
            var preferences = java.util.prefs.Preferences.userRoot().node("pindb-test/" + java.util.UUID.randomUUID());
            try (var database = org.pindb.db.DatabaseService.create(databasePath, "Household Inventory", "",
                    List.of(field(1, "Item", FieldType.TEXT, 0)), DatabaseView.TABLE, 10)) {
                SettingsService settings = new SettingsService(preferences, directory.resolve("notes.md"));
                var dialog = new org.pindb.ui.PrintOptionsDialog(null, settings, database, database.fields());
                var input = (javafx.scene.control.TextField) ((javafx.scene.control.ScrollPane) dialog.getDialogPane().getContent()).getContent().lookup("#custom-report-title");
                assertEquals("", input.getText());
                input.setText("  Living Room Electronics  ");
                var continueButton = dialog.getDialogPane().getButtonTypes().getFirst();
                PrintOptions chosen = dialog.getResultConverter().call(continueButton);
                assertEquals("Living Room Electronics", chosen.reportTitle());
                var returned = new org.pindb.ui.PrintOptionsDialog(null, settings, database, database.fields(), chosen);
                var restored = (javafx.scene.control.TextField) ((javafx.scene.control.ScrollPane) returned.getDialogPane().getContent()).getContent().lookup("#custom-report-title");
                assertEquals("Living Room Electronics", restored.getText());
                restored.clear();
                PrintOptions blank = returned.getResultConverter().call(returned.getDialogPane().getButtonTypes().getFirst());
                assertEquals("Household Inventory", blank.effectiveReportTitle(database.info().name()));
                assertEquals("Household Inventory", database.info().name());
                assertEquals(databasePath.toAbsolutePath().normalize(), database.path());
            } finally {
                preferences.removeNode();
                try (var paths = java.nio.file.Files.walk(directory)) {
                    for (Path path : paths.sorted(java.util.Comparator.reverseOrder()).toList()) {
                        java.nio.file.Files.deleteIfExists(path);
                    }
                }
            }
        });
    }

    @Test
    void marginSettingsRoundTripAndFullSheetPreviewMatchesFallbackPlacement() throws Exception {
        runOnFxThread(() -> {
            Path directory = java.nio.file.Files.createTempDirectory("pindb-print-margins-");
            var preferences = java.util.prefs.Preferences.userRoot().node("pindb-test/" + java.util.UUID.randomUUID());
            try (var database = org.pindb.db.DatabaseService.create(directory.resolve("margins.pindb"),
                    "Margins", "", List.of(field(1, "Item", FieldType.TEXT, 0)), DatabaseView.TABLE, 10)) {
                SettingsService settings = new SettingsService(preferences, directory.resolve("notes.md"));
                var dialog = new org.pindb.ui.PrintOptionsDialog(null, settings, database, database.fields());
                var root = ((javafx.scene.control.ScrollPane) dialog.getDialogPane().getContent()).getContent();
                var preset = (javafx.scene.control.ComboBox<String>) root.lookup("#print-margin-preset");
                var top = (javafx.scene.control.TextField) root.lookup("#print-margin-top");
                var bottom = (javafx.scene.control.TextField) root.lookup("#print-margin-bottom");
                var left = (javafx.scene.control.TextField) root.lookup("#print-margin-left");
                var right = (javafx.scene.control.TextField) root.lookup("#print-margin-right");
                var continueButton = dialog.getDialogPane().getButtonTypes().getFirst();
                assertEquals(PrintMargins.NARROW, dialog.getResultConverter().call(continueButton).margins());
                assertEquals("Narrow (0.5 in)", preset.getValue());
                preset.setValue("Wide (1.5 in)");
                assertEquals("1.5", top.getText());
                assertEquals(PrintMargins.WIDE, dialog.getResultConverter().call(continueButton).margins());
                top.setText("0.5");
                bottom.setText("1.25");
                left.setText("0.75");
                right.setText("1.5");
                assertEquals("Custom", preset.getValue());
                PrintOptions chosen = dialog.getResultConverter().call(continueButton);
                assertEquals(PrintMargins.fromInches(0.5, 1.25, 0.75, 1.5), chosen.margins());
                var returned = new org.pindb.ui.PrintOptionsDialog(null, settings, database, database.fields(), chosen);
                assertEquals(chosen.margins(), returned.getResultConverter()
                        .call(returned.getDialogPane().getButtonTypes().getFirst()).margins());
                top.setText("-1");
                assertTrue(dialog.getDialogPane().lookupButton(continueButton).isDisable());
                top.setText("0.5");
                assertFalse(dialog.getDialogPane().lookupButton(continueButton).isDisable());

                for (boolean landscape : List.of(false, true)) {
                    PrintGeometry geometry = PrintGeometry.resolve(landscape ? 792 : 612, landscape ? 612 : 792,
                            chosen.margins(), new PrintMargins(12, 12, 12, 12));
                    PrintService.PrintArea area = geometry.contentArea();
                    javafx.scene.layout.Pane page = new javafx.scene.layout.Pane();
                    page.setStyle("-fx-background-color: white;");
                    page.setPrefSize(area.width(), area.height());
                    var first = new javafx.scene.shape.Rectangle(2, 2, 10, 10);
                    first.setFill(javafx.scene.paint.Color.RED);
                    var last = new javafx.scene.shape.Rectangle(area.width() - 12, area.height() - 12, 10, 10);
                    last.setFill(javafx.scene.paint.Color.BLUE);
                    page.getChildren().addAll(first, last);
                    var preview = PrintService.snapshotSheet(page, geometry);
                    var content = PrintService.renderFallbackPage(page, area);
                    var output = new java.awt.image.BufferedImage((int) (geometry.paperWidth() * 2),
                            (int) (geometry.paperHeight() * 2), java.awt.image.BufferedImage.TYPE_INT_ARGB);
                    var graphics = output.createGraphics();
                    try {
                        graphics.setColor(java.awt.Color.WHITE);
                        graphics.fillRect(0, 0, output.getWidth(), output.getHeight());
                        graphics.scale(2, 2);
                        PrintService.drawFallbackPage(graphics, content, geometry);
                    } finally {
                        graphics.dispose();
                    }
                    assertEquals(output.getWidth(), (int) preview.getWidth());
                    assertEquals(output.getHeight(), (int) preview.getHeight());
                    int x1 = (int) (geometry.margins().left() * 2) + 12;
                    int y1 = (int) (geometry.margins().top() * 2) + 12;
                    int x2 = (int) ((geometry.paperWidth() - geometry.margins().right()) * 2) - 12;
                    int y2 = (int) ((geometry.paperHeight() - geometry.margins().bottom()) * 2) - 12;
                    assertEquals(0xffff0000, preview.getPixelReader().getArgb(x1, y1));
                    assertEquals(0xff0000ff, preview.getPixelReader().getArgb(x2, y2));
                    for (int[] point : new int[][]{{x1, y1}, {x2, y2}, {2, 2}, {2, y2}, {x2, 2}}) {
                        assertEquals(preview.getPixelReader().getArgb(point[0], point[1]),
                                output.getRGB(point[0], point[1]));
                    }
                    assertEquals(0xffffffff, output.getRGB(2, 2));
                    assertNull(page.getScene());
                }
            } finally {
                preferences.removeNode();
                try (var paths = java.nio.file.Files.walk(directory)) {
                    for (Path path : paths.sorted(java.util.Comparator.reverseOrder()).toList()) {
                        java.nio.file.Files.deleteIfExists(path);
                    }
                }
            }
        });
    }

    @Test
    void widerMarginsRecalculateColumnWidthsAndPageCount() throws Exception {
        runOnFxThread(() -> {
            List<FieldDefinition> fields = List.of(field(1, "Code", FieldType.TEXT, 0),
                    field(2, "Description", FieldType.TEXT, 1));
            DatabaseInfo info = new DatabaseInfo(Path.of("margin-pagination.pindb"), "Margins", "", 1,
                    DatabaseView.TABLE, false, 10);
            LocalDateTime now = LocalDateTime.of(2026, 12, 15, 8, 0);
            List<RecordData> records = new ArrayList<>();
            for (int i = 0; i < 80; i++) {
                records.add(new RecordData(i + 1, now, now, null,
                        new LinkedHashMap<>(Map.of(1L, "A" + i, 2L, "Sample entry"))));
            }
            for (boolean landscape : List.of(false, true)) {
                for (PrintArrangement arrangement : PrintArrangement.values()) {
                    int previousPages = 0;
                    double previousWidth = Double.MAX_VALUE;
                    for (PrintMargins margins : List.of(PrintMargins.NARROW, PrintMargins.NORMAL, PrintMargins.WIDE)) {
                        PrintOptions options = new PrintOptions(arrangement, landscape, true, false,
                                true, true, false, List.of(1L, 2L), Map.of(1L, 1.0, 2L, 3.0), "", margins);
                        PrintGeometry geometry = PrintGeometry.resolve(landscape ? 792 : 612, landscape ? 612 : 792,
                                margins, new PrintMargins(12, 12, 12, 12));
                        var pages = PrintService.printablePages(info, fields, records, options, geometry.contentArea());
                        assertTrue(pages.size() >= previousPages);
                        if (arrangement == PrintArrangement.COLUMNS) {
                            var grid = (GridPane) ((BorderPane) pages.getFirst()).getCenter();
                            double width = grid.getColumnConstraints().stream()
                                    .mapToDouble(c -> c.getPrefWidth()).sum();
                            assertTrue(width < previousWidth);
                            assertEquals(geometry.contentArea().width() - 8, width, 0.001);
                            previousWidth = width;
                        }
                        previousPages = pages.size();
                    }
                }
            }
        });
    }

    @Test
    void longNarrowGlyphValuesAreMeasuredInsteadOfRejectedByCharacterCount() throws Exception {
        runOnFxThread(() -> {
            FieldDefinition field = field(1, "Description", FieldType.TEXT, 0);
            DatabaseInfo info = new DatabaseInfo(Path.of("measured-print.pindb"), "Measured report", "", 1,
                    DatabaseView.TABLE, false, 10);
            LocalDateTime now = LocalDateTime.of(2026, 12, 15, 8, 0);
            // A long string of narrow glyphs fits, although the old seven-point
            // character estimate predicted a height greater than a whole page.
            RecordData oversized = new RecordData(2, now, now, null,
                    new LinkedHashMap<>(Map.of(1L, "An explicit line\n".repeat(150))));
            PrintGeometry geometry = PrintGeometry.resolve(612, 792, PrintMargins.NORMAL,
                    new PrintMargins(12, 12, 12, 12));
            for (PrintArrangement arrangement : PrintArrangement.values()) {
                // Row layout reserves a separate field-name column.
                String narrow = "i".repeat(arrangement == PrintArrangement.COLUMNS ? 3000 : 2400);
                RecordData fitting = new RecordData(1, now, now, null,
                        new LinkedHashMap<>(Map.of(1L, narrow)));
                PrintOptions options = new PrintOptions(arrangement, false, true, false,
                        true, true, false, List.of(1L));
                var pages = PrintService.printablePages(info, List.of(field), List.of(fitting),
                        options, geometry.contentArea());
                assertEquals(1, pages.size());
                PrintService.withPageLayout(pages.getFirst(), geometry.contentArea(), printable -> {
                    BorderPane report = (BorderPane) printable;
                    Label value = report.getCenter().lookupAll(".label").stream()
                            .filter(node -> node instanceof Label label && narrow.equals(label.getText()))
                            .map(Label.class::cast).findFirst().orElseThrow();
                    assertTrue(value.getHeight() + 1 >= value.prefHeight(value.getWidth()),
                            "Measured text must not be clipped.");
                    assertTrue(report.getCenter().getBoundsInParent().getMaxY()
                            <= report.getBottom().getBoundsInParent().getMinY() + 0.01);
                    return null;
                });
                org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
                        () -> PrintService.printablePages(info, List.of(field), List.of(oversized),
                                options, geometry.contentArea()));
            }
        });
    }

    @Test
    void printedTableEndsAtLastRowWithoutBorderInUnusedPageSpace() throws Exception {
        runOnFxThread(() -> {
            FieldDefinition code = field(1, "Code", FieldType.TEXT, 0);
            FieldDefinition description = field(2, "Description", FieldType.TEXT, 1);
            List<FieldDefinition> fields = List.of(code, description);
            DatabaseInfo info = new DatabaseInfo(Path.of("border-test.pindb"), "Sample Report", "", 1,
                    DatabaseView.TABLE, false, 10);
            LocalDateTime now = LocalDateTime.of(2026, 12, 15, 8, 0);
            List<RecordData> records = new ArrayList<>();
            for (int i = 0; i < 25; i++) {
                records.add(new RecordData(i + 1, now, now, null,
                        new LinkedHashMap<>(Map.of(1L, "A" + i, 2L, "Example entry"))));
            }

            for (boolean landscape : List.of(false, true)) {
                PrintService.PrintArea area = landscape
                        ? new PrintService.PrintArea(684, 504) : new PrintService.PrintArea(504, 684);
                for (boolean repeatHeadings : List.of(false, true)) {
                    PrintOptions options = new PrintOptions(PrintArrangement.COLUMNS,
                            landscape, true, true, true, repeatHeadings, false,
                            List.of(1L, 2L), Map.of(1L, 1.0, 2L, 3.0));
                    for (List<RecordData> sample : List.of(List.<RecordData>of(),
                            records.subList(0, 1), records)) {
                        List<Node> pages = PrintService.printablePages(info, fields, sample, options, area);
                        if (sample.size() == records.size()) {
                            assertTrue(pages.size() > 1, "Need a partially filled final page.");
                        }
                        BorderPane page = (BorderPane) pages.getLast();
                        double[] blankStrip = PrintService.withPageLayout(page, area, printable -> {
                            BorderPane report = (BorderPane) printable;
                            GridPane grid = (GridPane) report.getCenter();
                            double lastCellBottom = grid.getChildren().stream()
                                    .mapToDouble(cell -> cell.getBoundsInParent().getMaxY())
                                    .max().orElseThrow();

                            assertEquals(lastCellBottom, grid.getHeight(), 1.0,
                                    "The outer border must stop at the last populated row.");
                            assertEquals(report.getTop().getBoundsInParent().getMaxY() + 8,
                                    grid.getLayoutY(), 1.0, "The table must stay at the top of the body.");
                            assertEquals(grid.getColumnConstraints().getFirst().getPrefWidth() * 3,
                                    grid.getColumnConstraints().get(1).getPrefWidth(), 0.01);
                            assertEquals("Page " + pages.size() + " of " + pages.size(),
                                    ((Label) report.getBottom()).getText());
                            double gridBottom = grid.getBoundsInParent().getMaxY();
                            double footerTop = report.getBottom().getBoundsInParent().getMinY();
                            assertTrue(footerTop - gridBottom > 40,
                                    "Unused page space should remain below the table.");
                            return new double[]{grid.getBoundsInParent().getMinX(),
                                    grid.getBoundsInParent().getMaxX(), (gridBottom + footerTop) / 2};
                        });

                        // Check the actual rendered output, including the position
                        // of the former extended border, not just layout properties.
                        var image = PrintService.renderFallbackPage(page, area);
                        int y = (int) Math.round(blankStrip[2] * image.getHeight() / area.height());
                        int fromX = Math.max(0, (int) Math.floor(blankStrip[0] * image.getWidth() / area.width()));
                        int toX = Math.min(image.getWidth() - 1,
                                (int) Math.ceil(blankStrip[1] * image.getWidth() / area.width()));
                        for (int x = fromX; x <= toX; x++) {
                            assertEquals(0xffffffff, image.getRGB(x, y),
                                    "Blank space below the table must be white and unbordered.");
                        }
                    }
                }
            }
        });
    }

    @Test
    void groupedReportsPackSmallGroupsAndKeepSubtotalsSeparateFromOverallSummaries() throws Exception {
        runOnFxThread(() -> {
            FieldDefinition category = field(1, "Category", FieldType.TEXT, 0);
            FieldDefinition item = field(2, "Item", FieldType.TEXT, 1);
            FieldDefinition amount = new FieldDefinition(3, "Amount", FieldType.CURRENCY, 2,
                    false, "", "", "", false, null, List.of(), SummaryType.SUM);
            List<FieldDefinition> fields = List.of(category, item, amount);
            DatabaseInfo info = new DatabaseInfo(Path.of("groups.pindb"), "Inventory", "", 1,
                    DatabaseView.TABLE, false, 10);
            LocalDateTime now = LocalDateTime.of(2026, 12, 15, 8, 0);
            var records = List.of(
                    new RecordData(4, now, now, null, Map.of(1L, "Tools", 2L, "Hammer", 3L, "10")),
                    new RecordData(3, now, now, null, Map.of(1L, "Books", 2L, "Novel", 3L, "25")),
                    new RecordData(2, now, now, null, Map.of(1L, "Tools", 2L, "Wrench", 3L, "5")),
                    new RecordData(1, now, now, null, Map.of(2L, "Unassigned", 3L, "7")));
            var area = new PrintService.PrintArea(648, 648);
            for (PrintArrangement arrangement : PrintArrangement.values()) {
                for (boolean groupTotals : List.of(false, true)) {
                    for (boolean overallTotals : List.of(false, true)) {
                        PrintOptions options = new PrintOptions(arrangement, false, true, false,
                                true, true, overallTotals, List.of(3L, 2L), Map.of(3L, 1.0, 2L, 3.0),
                                "Grouped inventory", PrintMargins.NORMAL, 1L, groupTotals);
                        List<Node> pages = PrintService.printablePages(info, fields, records, options, area);
                        var allText = pages.stream().flatMap(page -> reportLabels(page).stream()).toList();
                        assertTrue(allText.indexOf("Category: Tools") < allText.indexOf("Category: Books"));
                        assertTrue(allText.indexOf("Hammer") < allText.indexOf("Wrench"));
                        assertTrue(allText.indexOf("Wrench") < allText.indexOf("Novel"));
                        assertTrue(allText.contains("Category: (No value)"));
                        assertEquals(groupTotals, allText.contains("Amount — Sum: $15.00"));
                        assertEquals(groupTotals, allText.contains("Amount — Sum: $25.00"));
                        assertEquals(groupTotals, allText.contains("Amount — Sum: $7.00"));
                        assertEquals(overallTotals, allText.contains("Amount — Sum: $47.00"));
                        assertEquals(overallTotals, allText.contains("Field Summaries"));
                        assertTrue(allText.contains("Grouped inventory"));
                        assertFalse(allText.contains("Category"), "Grouping field need not be a printed field.");
                        var firstBody = (javafx.scene.layout.VBox) ((BorderPane) pages.getFirst()).getCenter();
                        assertTrue(firstBody.getChildren().size() >= 2, "Small groups should share available page space.");
                        if (arrangement == PrintArrangement.COLUMNS) {
                            var section = (javafx.scene.layout.VBox) firstBody.getChildren().getFirst();
                            var grid = (GridPane) section.getChildren().get(1);
                            assertEquals("Amount", ((Label) grid.getChildren().getFirst()).getText());
                            assertEquals(3 * grid.getColumnConstraints().getFirst().getPrefWidth(),
                                    grid.getColumnConstraints().get(1).getPrefWidth(), 0.01);
                        }
                    }
                }
            }
        });
    }

    @Test
    void longGroupsContinueAcrossPagesWithoutLosingRecordsOrRepeatingSubtotals() throws Exception {
        runOnFxThread(() -> {
            FieldDefinition category = field(1, "Category", FieldType.TEXT, 0);
            FieldDefinition item = field(2, "Item", FieldType.TEXT, 1);
            FieldDefinition amount = new FieldDefinition(3, "Amount", FieldType.CURRENCY, 2,
                    false, "", "", "", false, null, List.of(), SummaryType.SUM);
            List<FieldDefinition> fields = List.of(category, item, amount);
            DatabaseInfo info = new DatabaseInfo(Path.of("group-pages.pindb"), "Inventory", "", 1,
                    DatabaseView.TABLE, false, 10);
            LocalDateTime now = LocalDateTime.of(2026, 12, 15, 8, 0);
            List<RecordData> records = new ArrayList<>();
            for (int i = 0; i < 36; i++) {
                records.add(new RecordData(i + 1, now, now, null,
                        Map.of(1L, "Long group", 2L, "Item-" + i, 3L, "1")));
            }
            records.add(new RecordData(37, now, now, null, Map.of(1L, "Small group", 2L, "Other item", 3L, "2")));
            for (boolean landscape : List.of(false, true)) {
                var geometry = PrintGeometry.resolve(landscape ? 792 : 612, landscape ? 612 : 792,
                        PrintMargins.WIDE, new PrintMargins(12, 12, 12, 12));
                for (PrintArrangement arrangement : PrintArrangement.values()) {
                    PrintOptions options = new PrintOptions(arrangement, landscape, true, false,
                            true, false, true, List.of(2L, 3L), Map.of(), "Grouped report",
                            PrintMargins.WIDE, 1L, true);
                    var pages = PrintService.printablePages(info, fields, records, options, geometry.contentArea());
                    assertTrue(pages.size() > 2);
                    var allText = pages.stream().flatMap(page -> reportLabels(page).stream()).toList();
                    assertTrue(allText.contains("Category: Long group (continued)"));
                    for (int i = 0; i < 36; i++) {
                        String text = "Item-" + i;
                        assertEquals(1L, allText.stream().filter(text::equals).count());
                    }
                    assertEquals(1L, allText.stream().filter("Amount — Sum: $36.00"::equals).count());
                    assertEquals(1L, allText.stream().filter("Amount — Sum: $38.00"::equals).count());
                    assertTrue(allText.indexOf("Amount — Sum: $36.00") < allText.indexOf("Category: Small group"));
                    for (int i = 0; i < pages.size(); i++) {
                        int pageNumber = i + 1;
                        PrintService.withPageLayout(pages.get(i), geometry.contentArea(), printable -> {
                            BorderPane report = (BorderPane) printable;
                            assertEquals("Page " + pageNumber + " of " + pages.size(), ((Label) report.getBottom()).getText());
                            var body = (javafx.scene.layout.VBox) report.getCenter();
                            double bottom = body.getChildren().stream().mapToDouble(child ->
                                    child.getBoundsInParent().getMaxY()).max().orElse(0);
                            assertTrue(bottom <= body.getHeight() + 1, "Grouped content must remain within the page body.");
                            return null;
                        });
                    }
                    var sheet = PrintService.snapshotSheet(pages.getFirst(), geometry);
                    assertEquals(geometry.paperWidth() * 2, sheet.getWidth(), 0.01);
                    assertEquals(geometry.paperHeight() * 2, sheet.getHeight(), 0.01);
                }
            }
        });
    }

    @Test
    void groupedSettingsRestoreSelectionAndDisableSubtotalsWhenUngrouped() throws Exception {
        runOnFxThread(() -> {
            Path directory = java.nio.file.Files.createTempDirectory("pindb-group-settings-");
            var preferences = java.util.prefs.Preferences.userRoot().node("pindb-test/" + java.util.UUID.randomUUID());
            try (var database = org.pindb.db.DatabaseService.create(directory.resolve("grouped.pindb"),
                    "Inventory", "", List.of(field(1, "Category", FieldType.TEXT, 0),
                    field(2, "Item", FieldType.TEXT, 1)), DatabaseView.TABLE, 10)) {
                SettingsService settings = new SettingsService(preferences, directory.resolve("notes.md"));
                var dialog = new org.pindb.ui.PrintOptionsDialog(null, settings, database, database.fields());
                var root = ((javafx.scene.control.ScrollPane) dialog.getDialogPane().getContent()).getContent();
                var group = (javafx.scene.control.ComboBox<?>) root.lookup("#print-group-field");
                var subtotals = (javafx.scene.control.CheckBox) root.lookup("#print-group-summaries");
                assertTrue(subtotals.isDisable());
                group.getSelectionModel().select(1);
                assertFalse(subtotals.isDisable());
                subtotals.setSelected(true);
                PrintOptions chosen = dialog.getResultConverter().call(dialog.getDialogPane().getButtonTypes().getFirst());
                assertEquals(Long.valueOf(database.fields().getFirst().id()), chosen.groupFieldId());
                assertTrue(chosen.includeGroupSummaries());
                var returned = new org.pindb.ui.PrintOptionsDialog(null, settings, database, database.fields(), chosen);
                var restored = returned.getResultConverter().call(returned.getDialogPane().getButtonTypes().getFirst());
                assertEquals(chosen.groupFieldId(), restored.groupFieldId());
                assertTrue(restored.includeGroupSummaries());
                group.getSelectionModel().select(0);
                assertFalse(subtotals.isSelected());
                assertTrue(subtotals.isDisable());
                assertNull(dialog.getResultConverter().call(dialog.getDialogPane().getButtonTypes().getFirst()).groupFieldId());
            } finally {
                preferences.removeNode();
                try (var paths = java.nio.file.Files.walk(directory)) {
                    for (Path path : paths.sorted(java.util.Comparator.reverseOrder()).toList()) {
                        java.nio.file.Files.deleteIfExists(path);
                    }
                }
            }
        });
    }

    private static List<String> reportLabels(Node node) {
        List<String> labels = new ArrayList<>();
        if (node instanceof Label label) {
            labels.add(label.getText());
        } else if (node instanceof javafx.scene.Parent parent) {
            for (Node child : parent.getChildrenUnmodifiable()) {
                labels.addAll(reportLabels(child));
            }
        }
        return labels;
    }

    private static Button button(Stage stage, String text) {
        return stage.getScene().getRoot().lookupAll(".button").stream()
                .filter(node -> node instanceof Button button && button.getText().equals(text))
                .map(Button.class::cast).findFirst().orElseThrow();
    }

    private static FieldDefinition field(long id, String name, FieldType type, int position) {
        return new FieldDefinition(id, name, type, position,
                false, "", "", "", false, null, List.of(), SummaryType.NONE);
    }

    private static void runOnFxThread(ThrowingRunnable action) throws Exception {
        CountDownLatch finished = new CountDownLatch(1);
        AtomicReference<Throwable> failure = new AtomicReference<>();
        Platform.runLater(() -> {
            try {
                action.run();
            } catch (Throwable throwable) {
                failure.set(throwable);
            } finally {
                finished.countDown();
            }
        });

        assertTrue(finished.await(60, TimeUnit.SECONDS), "JavaFX test action timed out.");
        if (failure.get() != null) {
            throw new AssertionError("JavaFX print layout test failed.", failure.get());
        }
    }

    @FunctionalInterface
    private interface ThrowingRunnable {
        void run() throws Exception;
    }
}
