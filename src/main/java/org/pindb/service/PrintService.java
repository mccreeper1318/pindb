package org.pindb.service;

import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.embed.swing.SwingFXUtils;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.print.PageLayout;
import javafx.print.PageOrientation;
import javafx.print.Printer;
import javafx.print.PrinterJob;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.SnapshotParameters;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.image.WritableImage;
import javafx.scene.canvas.Canvas;
import javafx.scene.paint.Color;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.text.Font;
import javafx.scene.transform.Scale;
import javafx.scene.Scene;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.pindb.model.DatabaseInfo;
import org.pindb.model.FieldDefinition;
import org.pindb.model.FieldType;
import org.pindb.model.PrintArrangement;
import org.pindb.model.PrintOptions;
import org.pindb.model.PrintMargins;
import org.pindb.model.RecordData;
import org.pindb.model.SummaryType;
import org.pindb.ui.PrintPreviewDialog;
import org.pindb.ui.UiUtil;

import javax.print.PrintServiceLookup;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.awt.print.PageFormat;
import java.awt.print.Printable;
import java.awt.print.PrinterException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;

public final class PrintService {
    private static final DateTimeFormatter PRINT_DATE = DateTimeFormatter.ofPattern("MMM d, uuuu h:mm a");
    private static final double HEADER_RESERVE = 38;
    private static final double FOOTER_RESERVE = 30;
    private static final double PAGE_PADDING = 12;
    private static final double CELL_BASE_HEIGHT = 25;
    private static final double TEXT_LINE_HEIGHT = 15;
    private static final double PAGE_RENDER_SCALE = 2.0;
    private static final double MIN_PRINT_COLUMN_WIDTH = 40.0;

    private PrintService() {
    }

    public enum PrintResult {
        PRINTED,
        CANCELLED,
        BACK_TO_SETTINGS
    }

    public static PrintResult print(Window owner, DatabaseInfo info, List<FieldDefinition> allFields,
                                    List<RecordData> records, PrintOptions options) {
        PrinterJob job = PrinterJob.createPrinterJob();
        if (job == null) {
            return printWithDesktopFallback(owner, info, allFields, records, options);
        }
        if (!job.showPrintDialog(owner)) {
            return PrintResult.CANCELLED;
        }

        boolean completed = false;
        try {
            Printer printer = job.getPrinter();
            PageLayout selectedLayout = job.getJobSettings().getPageLayout();
            PageOrientation orientation = options.landscape() ? PageOrientation.LANDSCAPE : PageOrientation.PORTRAIT;
            PageLayout hardware = printer.createPageLayout(selectedLayout.getPaper(), orientation,
                    Printer.MarginType.HARDWARE_MINIMUM);
            double paperWidth = hardware.getPrintableWidth() + hardware.getLeftMargin() + hardware.getRightMargin();
            double paperHeight = hardware.getPrintableHeight() + hardware.getTopMargin() + hardware.getBottomMargin();
            PrintGeometry requested = PrintGeometry.resolve(paperWidth, paperHeight, options.margins(), layoutMargins(hardware));
            PrintMargins margins = requested.margins();
            PageLayout pageLayout = printer.createPageLayout(hardware.getPaper(), orientation,
                    margins.left(), margins.right(), margins.top(), margins.bottom());
            job.getJobSettings().setPageLayout(pageLayout);
            // Use the layout actually accepted by the job. Never silently shrink the requested margins.
            PageLayout acceptedLayout = job.getJobSettings().getPageLayout();
            PrintMargins accepted = layoutMargins(acceptedLayout);
            if (acceptedLayout.getPageOrientation() != orientation
                    || Math.abs(acceptedLayout.getPrintableWidth() + accepted.left() + accepted.right() - paperWidth) > 0.01
                    || Math.abs(acceptedLayout.getPrintableHeight() + accepted.top() + accepted.bottom() - paperHeight) > 0.01
                    || !PrintGeometry.covers(accepted, margins)) {
                throw new IllegalArgumentException("The printer could not apply these margins. Choose larger margins or a different printer.");
            }
            PrintGeometry geometry = new PrintGeometry(paperWidth, paperHeight, accepted);
            PrintArea area = geometry.contentArea();
            List<Node> pages = printablePages(info, allFields, records, options, area);
            PrintPreviewDialog.Result preview = previewDialog(owner, info.name(), pages, geometry, options.margins()).showAndWait();
            if (preview == PrintPreviewDialog.Result.BACK_TO_SETTINGS) {
                return PrintResult.BACK_TO_SETTINGS;
            }
            if (preview != PrintPreviewDialog.Result.PRINT) {
                return PrintResult.CANCELLED;
            }

            for (Node printablePage : pages) {
                if (!withPageLayout(printablePage, area, page -> job.printPage(acceptedLayout, page))) {
                    return PrintResult.CANCELLED;
                }
            }
            completed = job.endJob();
            return completed ? PrintResult.PRINTED : PrintResult.CANCELLED;
        } catch (IllegalArgumentException exception) {
            UiUtil.warning(owner, "Adjust Print Settings", exception.getMessage());
            return PrintResult.BACK_TO_SETTINGS;
        } finally {
            if (!completed) {
                job.cancelJob();
            }
        }
    }

    private static PrintMargins layoutMargins(PageLayout layout) {
        return new PrintMargins(layout.getTopMargin(), layout.getBottomMargin(),
                layout.getLeftMargin(), layout.getRightMargin());
    }

    private static PrintResult printWithDesktopFallback(Window owner, DatabaseInfo info,
                                                    List<FieldDefinition> allFields,
                                                    List<RecordData> records, PrintOptions options) {
        javax.print.PrintService[] services;
        try {
            services = PrintServiceLookup.lookupPrintServices(null, null);
        } catch (RuntimeException exception) {
            UiUtil.error(owner, "Printing Unavailable",
                    "JavaFX could not find a printer, and PinDB could not query the system print service.", exception);
            return PrintResult.CANCELLED;
        }

        if (services.length == 0) {
            UiUtil.warning(owner, "Printing Unavailable",
                    "Neither JavaFX nor the system Java/CUPS print service could find a configured printer. "
                            + "Check that the printer is enabled in system settings and that the CUPS service is running.");
            return PrintResult.CANCELLED;
        }

        try {
            java.awt.print.PrinterJob awtJob = java.awt.print.PrinterJob.getPrinterJob();
            if (awtJob.getPrintService() == null) {
                awtJob.setPrintService(services[0]);
            }
            javax.print.attribute.HashPrintRequestAttributeSet attributes =
                    new javax.print.attribute.HashPrintRequestAttributeSet();
            if (!awtJob.printDialog(attributes)) {
                return PrintResult.CANCELLED;
            }

            PageFormat selected = awtJob.getPageFormat(attributes);
            PageFormat pageFormat = awtJob.validatePage(PrintGeometry.fullSheetRequest(selected, options.landscape()));
            PrintGeometry geometry = PrintGeometry.resolve(pageFormat.getWidth(), pageFormat.getHeight(),
                    options.margins(), PrintGeometry.imageableMargins(pageFormat));
            attributes.add(options.landscape()
                    ? javax.print.attribute.standard.OrientationRequested.LANDSCAPE
                    : javax.print.attribute.standard.OrientationRequested.PORTRAIT);
            // Preserve the user's selected copies and other print attributes, but use
            // the validated physical paper rectangle rather than dialog default margins.
            java.awt.print.Paper validatedPaper = pageFormat.getPaper();
            attributes.add(new javax.print.attribute.standard.MediaPrintableArea(
                    (float) (validatedPaper.getImageableX() / 72),
                    (float) (validatedPaper.getImageableY() / 72),
                    (float) (validatedPaper.getImageableWidth() / 72),
                    (float) (validatedPaper.getImageableHeight() / 72),
                    javax.print.attribute.standard.MediaPrintableArea.INCH));
            PrintArea area = geometry.contentArea();
            List<Node> pages = printablePages(info, allFields, records, options, area);
            PrintPreviewDialog.Result preview = previewDialog(owner, info.name(), pages, geometry, options.margins()).showAndWait();
            if (preview == PrintPreviewDialog.Result.BACK_TO_SETTINGS) {
                return PrintResult.BACK_TO_SETTINGS;
            }
            if (preview != PrintPreviewDialog.Result.PRINT) {
                return PrintResult.CANCELLED;
            }

            OnDemandPageSource<Node, BufferedImage> renderedPages =
                    new OnDemandPageSource<>(pages, page -> renderFallbackPageOnFxThread(page, area));
            PageFormat finalPageFormat = pageFormat;

            Stage progressStage = new Stage();
            progressStage.initOwner(owner);
            progressStage.initModality(Modality.WINDOW_MODAL);
            progressStage.setTitle("Printing " + info.name());
            Label status = new Label("Preparing print job…");
            ProgressBar progress = new ProgressBar(0);
            progress.setPrefWidth(320);
            Button cancel = new Button("Cancel");
            VBox progressBox = new VBox(12, status, progress, cancel);
            progressBox.setPadding(new Insets(18));
            progressBox.setAlignment(Pos.CENTER);
            progressStage.setScene(new Scene(progressBox));
            progressStage.setResizable(false);

            AtomicBoolean cancelled = new AtomicBoolean();
            AtomicBoolean completed = new AtomicBoolean();
            AtomicReference<Throwable> failure = new AtomicReference<>();
            awtJob.setPrintable((graphics, format, pageIndex) -> {
                if (cancelled.get()) {
                    return Printable.NO_SUCH_PAGE;
                }
                if (pageIndex < 0 || pageIndex >= renderedPages.size()) {
                    return Printable.NO_SUCH_PAGE;
                }
                if (!geometry.fits(format)) {
                    throw new PrinterException("The printer changed the paper size or printable bounds after preview.");
                }
                BufferedImage image = renderedPages.render(pageIndex);
                drawFallbackPage((Graphics2D) graphics, image, geometry);
                int completedPages = pageIndex + 1;
                Platform.runLater(() -> {
                    status.setText("Printing page " + completedPages + " of " + renderedPages.size() + "…");
                    progress.setProgress(completedPages / (double) renderedPages.size());
                });
                return Printable.PAGE_EXISTS;
            }, finalPageFormat);

            Task<Void> printTask = new Task<>() {
                @Override
                protected Void call() throws Exception {
                    awtJob.print(attributes);
                    return null;
                }
            };
            printTask.setOnSucceeded(event -> {
                completed.set(true);
                progressStage.close();
            });
            printTask.setOnFailed(event -> {
                failure.set(printTask.getException());
                progressStage.close();
            });
            printTask.setOnCancelled(event -> progressStage.close());
            cancel.setOnAction(event -> {
                cancelled.set(true);
                awtJob.cancel();
                printTask.cancel(true);
            });
            progressStage.setOnCloseRequest(event -> {
                event.consume();
                cancel.fire();
            });

            Thread.ofVirtual().name("pindb-print-fallback").start(printTask);
            progressStage.showAndWait();

            if (failure.get() != null) {
                UiUtil.error(owner, "Printing Failed",
                        "The system printer was detected, but PinDB could not submit the print job.", failure.get());
                return PrintResult.CANCELLED;
            }
            return completed.get() && !cancelled.get() ? PrintResult.PRINTED : PrintResult.CANCELLED;
        } catch (IllegalArgumentException exception) {
            UiUtil.warning(owner, "Adjust Print Settings", exception.getMessage());
            return PrintResult.BACK_TO_SETTINGS;
        } catch (PrinterException | RuntimeException exception) {
            UiUtil.error(owner, "Printing Failed",
                    "The system printer was detected, but PinDB could not submit the print job.", exception);
            return PrintResult.CANCELLED;
        }
    }

    private static BufferedImage renderFallbackPageOnFxThread(Node page, PrintArea area) {
        if (Platform.isFxApplicationThread()) {
            return renderFallbackPage(page, area);
        }

        CountDownLatch ready = new CountDownLatch(1);
        AtomicReference<BufferedImage> image = new AtomicReference<>();
        AtomicReference<RuntimeException> failure = new AtomicReference<>();
        Platform.runLater(() -> {
            try {
                image.set(renderFallbackPage(page, area));
            } catch (RuntimeException exception) {
                failure.set(exception);
            } finally {
                ready.countDown();
            }
        });
        try {
            ready.await();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("Printing was interrupted while rendering a page.", exception);
        }
        if (failure.get() != null) {
            throw failure.get();
        }
        return image.get();
    }

    static PrintPreviewDialog previewDialog(Window owner, String databaseName, List<Node> pages, PrintArea area) {
        OnDemandPageSource<Node, WritableImage> source = new OnDemandPageSource<>(
                pages, page -> snapshotPage(page, area));
        return new PrintPreviewDialog(owner, databaseName, source.size(),
                area.width(), area.height(), source::render);
    }

    static PrintPreviewDialog previewDialog(Window owner, String databaseName, List<Node> pages,
                                            PrintGeometry geometry, PrintMargins requested) {
        OnDemandPageSource<Node, WritableImage> source = new OnDemandPageSource<>(
                pages, page -> snapshotSheet(page, geometry));
        PrintMargins applied = geometry.margins();
        String details = String.format(Locale.ROOT,
                "Page margins (inches): top %.2f, bottom %.2f, left %.2f, right %.2f.",
                applied.top() / 72, applied.bottom() / 72, applied.left() / 72, applied.right() / 72);
        if (!applied.equals(requested)) {
            details += " Adjusted to the selected printer's supported margins.";
        }
        return new PrintPreviewDialog(owner, databaseName, source.size(),
                geometry.paperWidth(), geometry.paperHeight(), source::render, details);
    }

    /** Full physical sheet preview; the native/fallback print content is rendered at the same offset. */
    static WritableImage snapshotSheet(Node page, PrintGeometry geometry) {
        WritableImage content = snapshotPage(page, geometry.contentArea());
        Canvas sheet = new Canvas(geometry.paperWidth() * PAGE_RENDER_SCALE,
                geometry.paperHeight() * PAGE_RENDER_SCALE);
        var graphics = sheet.getGraphicsContext2D();
        graphics.setFill(Color.WHITE);
        graphics.fillRect(0, 0, sheet.getWidth(), sheet.getHeight());
        graphics.drawImage(content, geometry.margins().left() * PAGE_RENDER_SCALE,
                geometry.margins().top() * PAGE_RENDER_SCALE,
                geometry.contentArea().width() * PAGE_RENDER_SCALE,
                geometry.contentArea().height() * PAGE_RENDER_SCALE);
        return sheet.snapshot(null, null);
    }

    // The printable node is laid out in a neutral, offscreen scene, not in the
    // preview window (whose theme, padding and alignment are presentation only).
    // Keep the scene attached for the actual native print/snapshot operation.
    static <T> T withPageLayout(Node page, PrintArea area, Function<Node, T> render) {
        if (page.getParent() != null || page.getScene() != null) {
            throw new IllegalStateException("Printable page is already attached to a scene.");
        }
        Group host = new Group();
        host.setAutoSizeChildren(false);
        host.getChildren().add(page);
        try {
            new Scene(host, area.width(), area.height());
            page.setTranslateX(0);
            page.setTranslateY(0);
            page.applyCss();
            page.resizeRelocate(0, 0, area.width(), area.height());
            if (page instanceof Parent parent) {
                parent.layout();
            }
            return render.apply(page);
        } finally {
            host.getChildren().clear();
        }
    }

    static WritableImage snapshotPage(Node page, PrintArea area) {
        return withPageLayout(page, area, printable -> {
            SnapshotParameters parameters = new SnapshotParameters();
            parameters.setTransform(new Scale(PAGE_RENDER_SCALE, PAGE_RENDER_SCALE));
            // Use the validated printable rectangle, not the node's potentially
            // overflowing visual bounds. The viewport is in transformed units.
            parameters.setViewport(new Rectangle2D(0, 0,
                    area.width() * PAGE_RENDER_SCALE, area.height() * PAGE_RENDER_SCALE));
            return printable.snapshot(parameters, null);
        });
    }

    static void drawFallbackPage(Graphics2D graphics, BufferedImage image, PrintGeometry geometry) {
        Graphics2D copy = (Graphics2D) graphics.create();
        try {
            // Coordinates are relative to the oriented physical sheet, not its imageable origin.
            copy.translate(geometry.margins().left(), geometry.margins().top());
            copy.drawImage(image, java.awt.geom.AffineTransform.getScaleInstance(
                    geometry.contentArea().width() / image.getWidth(),
                    geometry.contentArea().height() / image.getHeight()), null);
        } finally {
            copy.dispose();
        }
    }

    static BufferedImage renderFallbackPage(Node page, PrintArea area) {
        return SwingFXUtils.fromFXImage(snapshotPage(page, area), null);
    }

    static List<Node> printablePages(DatabaseInfo info, List<FieldDefinition> allFields,
                                             List<RecordData> records, PrintOptions options, PrintArea area) {
        List<FieldDefinition> fields = selectedFields(allFields, options.fieldIds());
        String reportTitle = options.effectiveReportTitle(info.name());
        String printDate = options.showPrintDate() ? "Printed " + PRINT_DATE.format(LocalDateTime.now()) : "";
        double bodyHeight = availableBodyHeight(options, area, headerReserve(reportTitle, printDate, area));
        List<Node> bodies = options.arrangement() == PrintArrangement.COLUMNS
                ? columnBodies(fields, records, options, area, bodyHeight)
                : rowBodies(fields, records, options, area, bodyHeight);
        if (options.includeSummaries()) {
            appendSummaryBody(bodies, fields, records, area, bodyHeight);
        }
        if (bodies.isEmpty()) {
            bodies.add(new Label("No entries in this database."));
        }

        int pageCount = bodies.size();
        List<Node> pages = new ArrayList<>(pageCount);
        for (int index = 0; index < pageCount; index++) {
            pages.add(page(bodies.get(index), options, reportTitle, printDate, index + 1, pageCount, area));
        }
        return pages;
    }

    static List<FieldDefinition> selectedFields(List<FieldDefinition> all, List<Long> selectedIds) {
        Map<Long, FieldDefinition> byId = new LinkedHashMap<>();
        all.forEach(field -> byId.put(field.id(), field));
        return selectedIds.stream().map(byId::get).filter(Objects::nonNull).toList();
    }

    private static List<Node> columnBodies(List<FieldDefinition> fields, List<RecordData> records,
                                           PrintOptions options, PrintArea area, double bodyHeight) {
        List<Node> pages = new ArrayList<>();
        List<Double> columnWidths = printableColumnWidths(area, fields, options.columnWidthWeights());
        if (columnWidths.stream().anyMatch(width -> width < 20)) {
            throw new IllegalArgumentException("The margins leave too little room for the selected columns. Reduce margins, select fewer fields, or use row layout.");
        }
        int index = 0;
        boolean firstPage = true;
        while (index < records.size() || (records.isEmpty() && firstPage)) {
            GridPane grid = tableGrid(fields, columnWidths);
            int row = 0;
            double used = 0;
            boolean headings = options.repeatHeadings() || firstPage;
            if (headings) {
                addHeadings(grid, fields, row++);
                used += estimateHeadingHeight(fields, columnWidths);
            }
            if (records.isEmpty()) {
                grid.add(tableCell("No entries in this database.", false), 0, row, Math.max(1, fields.size()), 1);
                pages.add(grid);
                break;
            }
            while (index < records.size()) {
                RecordData record = records.get(index);
                double rowHeight = estimateRecordRowHeight(fields, record, columnWidths);
                if (row > (headings ? 1 : 0) && used + rowHeight > bodyHeight) {
                    break;
                }
                if (used + rowHeight > bodyHeight) {
                    throw new IllegalArgumentException("An entry is too tall for the printable area. Reduce margins, select fewer fields, or choose larger paper.");
                }
                for (int col = 0; col < fields.size(); col++) {
                    FieldDefinition field = fields.get(col);
                    grid.add(tableCell(UiUtil.formatValue(field, record.value(field.id())), false), col, row);
                }
                row++;
                used += Math.min(rowHeight, bodyHeight);
                index++;
                if (used >= bodyHeight) {
                    break;
                }
            }
            pages.add(grid);
            firstPage = false;
        }
        return pages;
    }

    private static List<Node> rowBodies(List<FieldDefinition> fields, List<RecordData> records,
                                        PrintOptions options, PrintArea area, double bodyHeight) {
        List<Node> pages = new ArrayList<>();
        double valueWidth = Math.max(1, area.width() - 175);
        int index = 0;
        if (records.isEmpty()) {
            pages.add(new Label("No entries in this database."));
            return pages;
        }
        while (index < records.size()) {
            VBox body = new VBox(12);
            double used = 0;
            while (index < records.size()) {
                RecordData record = records.get(index);
                double recordHeight = estimateRecordBlockHeight(fields, record, valueWidth);
                if (!body.getChildren().isEmpty() && used + recordHeight + 12 > bodyHeight) {
                    break;
                }
                if (recordHeight + 12 > bodyHeight) {
                    throw new IllegalArgumentException("An entry is too tall for the printable area. Reduce margins, select fewer fields, or choose larger paper.");
                }
                body.getChildren().add(recordBlock(fields, record));
                used += Math.min(recordHeight + 12, bodyHeight);
                index++;
                if (used >= bodyHeight) {
                    break;
                }
            }
            pages.add(body);
        }
        return pages;
    }

    static GridPane tableGrid(List<FieldDefinition> fields, double columnWidth) {
        return tableGrid(fields, java.util.Collections.nCopies(Math.max(1, fields.size()), columnWidth));
    }

    static GridPane tableGrid(List<FieldDefinition> fields, List<Double> columnWidths) {
        GridPane grid = new GridPane();
        // GridPane grid lines are intended for debugging and can render inconsistently
        // when wrapped cells make one row taller than its neighbors. Draw the printable
        // table with explicit cell borders instead.
        grid.setGridLinesVisible(false);
        grid.setStyle("-fx-border-color: #9aa7b4; -fx-border-width: 1 0 0 1;");
        int count = Math.max(1, fields.size());
        double totalWidth = columnWidths.stream().mapToDouble(Double::doubleValue).sum();
        grid.setMinWidth(totalWidth);
        grid.setPrefWidth(totalWidth);
        grid.setMaxWidth(totalWidth);
        // The center of a report page has more space than the table may need.
        // Limit the bordered grid to its actual row heights, not the full body area.
        grid.setMaxHeight(Region.USE_PREF_SIZE);
        for (int i = 0; i < count; i++) {
            double width = i < columnWidths.size() ? columnWidths.get(i) : totalWidth / count;
            ColumnConstraints constraints = new ColumnConstraints(width, width, width);
            constraints.setHgrow(Priority.NEVER);
            grid.getColumnConstraints().add(constraints);
        }
        return grid;
    }

    private static void addHeadings(GridPane grid, List<FieldDefinition> fields, int row) {
        for (int col = 0; col < fields.size(); col++) {
            grid.add(tableCell(fields.get(col).name(), true), col, row);
        }
    }

    private static VBox recordBlock(List<FieldDefinition> fields, RecordData record) {
        Label recordTitle = new Label("Entry " + record.id());
        recordTitle.setStyle("-fx-font-weight: bold; -fx-font-size: 13px; -fx-text-fill: black;");
        GridPane grid = new GridPane();
        grid.setGridLinesVisible(true);
        grid.getColumnConstraints().add(new ColumnConstraints(150));
        ColumnConstraints valueColumn = new ColumnConstraints();
        valueColumn.setHgrow(Priority.ALWAYS);
        grid.getColumnConstraints().add(valueColumn);
        for (int row = 0; row < fields.size(); row++) {
            FieldDefinition field = fields.get(row);
            grid.add(cell(field.name(), true), 0, row);
            grid.add(cell(UiUtil.formatValue(field, record.value(field.id())), false), 1, row);
        }
        return new VBox(5, recordTitle, grid);
    }

    private static void appendSummaryBody(List<Node> bodies, List<FieldDefinition> fields,
                                          List<RecordData> records, PrintArea area, double bodyHeight) {
        List<Map.Entry<FieldDefinition, String>> entries = new ArrayList<>(summaries(fields, records).entrySet());
        if (entries.isEmpty()) {
            return;
        }
        double lineWidth = Math.max(80, area.width() - 16);
        int index = 0;
        int summaryPage = 1;
        while (index < entries.size()) {
            VBox summary = new VBox(6);
            Label title = new Label(summaryPage == 1 ? "Field Summaries" : "Field Summaries (continued)");
            title.setFont(Font.font(15));
            title.setStyle("-fx-font-weight: bold; -fx-text-fill: black;");
            summary.getChildren().add(title);
            double used = 34;
            while (index < entries.size()) {
                Map.Entry<FieldDefinition, String> entry = entries.get(index);
                String text = entry.getKey().name() + " — "
                        + entry.getKey().summaryType().displayName() + ": " + entry.getValue();
                double lineHeight = estimateTextHeight(text, lineWidth) + 6;
                if (summary.getChildren().size() > 1 && used + lineHeight > bodyHeight) {
                    break;
                }
                if (used + lineHeight > bodyHeight) {
                    throw new IllegalArgumentException("A summary cannot fit inside the printable area. Reduce margins or choose larger paper.");
                }
                Label line = new Label(text);
                line.setWrapText(true);
                line.setMaxWidth(lineWidth);
                line.setStyle("-fx-text-fill: black;");
                summary.getChildren().add(line);
                used += Math.min(lineHeight, bodyHeight);
                index++;
                if (used >= bodyHeight) {
                    break;
                }
            }
            bodies.add(summary);
            summaryPage++;
        }
    }

    static Map<FieldDefinition, String> summaries(List<FieldDefinition> fields, List<RecordData> records) {
        LinkedHashMap<FieldDefinition, String> result = new LinkedHashMap<>();
        NumberFormat currency = NumberFormat.getCurrencyInstance(Locale.US);
        for (FieldDefinition field : fields) {
            SummaryType type = field.summaryType();
            if (type == SummaryType.NONE) {
                continue;
            }
            List<String> values = records.stream()
                    .map(record -> record.value(field.id()))
                    .filter(value -> value != null && !value.isBlank())
                    .toList();
            if (type == SummaryType.COUNT) {
                result.put(field, String.valueOf(values.size()));
                continue;
            }
            if (!field.type().isNumeric()) {
                result.put(field, "Not available");
                continue;
            }
            List<BigDecimal> numbers = values.stream().map(value -> {
                try {
                    return new BigDecimal(value);
                } catch (NumberFormatException ignored) {
                    return null;
                }
            }).filter(Objects::nonNull).toList();
            BigDecimal value = switch (type) {
                case SUM -> numbers.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
                case AVERAGE -> numbers.isEmpty() ? BigDecimal.ZERO
                        : numbers.stream().reduce(BigDecimal.ZERO, BigDecimal::add)
                        .divide(BigDecimal.valueOf(numbers.size()), 4, RoundingMode.HALF_UP);
                case MINIMUM -> numbers.stream().min(Comparator.naturalOrder()).orElse(BigDecimal.ZERO);
                case MAXIMUM -> numbers.stream().max(Comparator.naturalOrder()).orElse(BigDecimal.ZERO);
                default -> BigDecimal.ZERO;
            };
            result.put(field, field.type() == FieldType.CURRENCY
                    ? currency.format(value) : value.stripTrailingZeros().toPlainString());
        }
        return result;
    }

    static double printableColumnWidth(PageLayout layout, int fieldCount) {
        return printableColumnWidth(new PrintArea(layout.getPrintableWidth(), layout.getPrintableHeight()), fieldCount);
    }

    private static double printableColumnWidth(PrintArea area, int fieldCount) {
        return Math.max(1, (area.width() - 8) / Math.max(1, fieldCount));
    }

    static List<Double> printableColumnWidths(PrintArea area, List<FieldDefinition> fields,
                                              Map<Long, Double> configuredWeights) {
        int count = Math.max(1, fields.size());
        double availableWidth = Math.max(1, area.width() - 8);
        if (fields.isEmpty()) {
            return List.of(availableWidth);
        }

        double minimum = Math.min(MIN_PRINT_COLUMN_WIDTH, availableWidth / count);
        List<Double> weights = fields.stream()
                .map(field -> {
                    Double configured = configuredWeights == null ? null : configuredWeights.get(field.id());
                    return configured != null && Double.isFinite(configured) && configured > 0 ? configured : 1.0;
                })
                .toList();

        double[] widths = new double[count];
        boolean[] fixed = new boolean[count];
        double remainingWidth = availableWidth;
        double remainingWeight = weights.stream().mapToDouble(Double::doubleValue).sum();

        boolean changed;
        do {
            changed = false;
            for (int i = 0; i < count; i++) {
                if (fixed[i]) {
                    continue;
                }
                double candidate = remainingWeight <= 0
                        ? remainingWidth / Math.max(1, count)
                        : remainingWidth * weights.get(i) / remainingWeight;
                if (candidate + 0.001 < minimum) {
                    widths[i] = minimum;
                    fixed[i] = true;
                    remainingWidth -= minimum;
                    remainingWeight -= weights.get(i);
                    changed = true;
                }
            }
        } while (changed && remainingWeight > 0);

        int lastFlexible = -1;
        for (int i = 0; i < count; i++) {
            if (!fixed[i]) {
                lastFlexible = i;
                widths[i] = remainingWeight <= 0
                        ? remainingWidth
                        : remainingWidth * weights.get(i) / remainingWeight;
            }
        }

        double assigned = java.util.Arrays.stream(widths).sum();
        if (lastFlexible >= 0) {
            widths[lastFlexible] += availableWidth - assigned;
        }

        return java.util.Arrays.stream(widths).boxed().toList();
    }

    private static double availableBodyHeight(PrintOptions options, PrintArea area, double headerReserve) {
        double reserved = PAGE_PADDING * 2 + headerReserve;
        if (options.showPageNumbers()) {
            reserved += FOOTER_RESERVE;
        }
        double available = area.height() - reserved;
        if (available < 100) {
            throw new IllegalArgumentException("The margins and report header leave too little space for entries. Reduce the margins or shorten the title.");
        }
        return available;
    }

    private static double estimateHeadingHeight(List<FieldDefinition> fields, List<Double> widths) {
        double tallest = CELL_BASE_HEIGHT;
        for (int i = 0; i < fields.size(); i++) {
            double width = i < widths.size() ? widths.get(i) : widths.getLast();
            tallest = Math.max(tallest, estimateTextHeight(fields.get(i).name(), width));
        }
        return tallest;
    }

    private static double estimateRecordRowHeight(List<FieldDefinition> fields, RecordData record,
                                                  List<Double> widths) {
        double tallest = CELL_BASE_HEIGHT;
        for (int i = 0; i < fields.size(); i++) {
            FieldDefinition field = fields.get(i);
            double width = i < widths.size() ? widths.get(i) : widths.getLast();
            tallest = Math.max(tallest,
                    estimateTextHeight(UiUtil.formatValue(field, record.value(field.id())), width));
        }
        return tallest;
    }

    private static double estimateRecordBlockHeight(List<FieldDefinition> fields, RecordData record, double width) {
        double fieldsHeight = fields.stream().mapToDouble(field -> Math.max(
                estimateTextHeight(field.name(), 150),
                estimateTextHeight(UiUtil.formatValue(field, record.value(field.id())), width))).sum();
        return 28 + fieldsHeight;
    }

    private static double estimateTextHeight(String text, double width) {
        String safe = text == null ? "" : text;
        int charactersPerLine = Math.max(1, (int) ((width - 12) / 7.0));
        int lines = 0;
        for (String explicitLine : safe.split("\\R", -1)) {
            lines += Math.max(1, (explicitLine.length() + charactersPerLine - 1) / charactersPerLine);
        }
        // A narrow margin-adjusted column may wrap much sooner than the
        // character estimate for wide glyphs. Use actual text bounds as a
        // conservative additional estimate, including cell padding.
        javafx.scene.text.Text measured = new javafx.scene.text.Text(safe);
        Font defaultFont = Font.getDefault();
        measured.setFont(Font.font(defaultFont.getFamily(), javafx.scene.text.FontWeight.BOLD, defaultFont.getSize()));
        measured.setWrappingWidth(Math.max(1, width - 12));
        return Math.max(Math.max(CELL_BASE_HEIGHT, 10 + lines * TEXT_LINE_HEIGHT),
                Math.ceil(measured.getLayoutBounds().getHeight()) + 10);
    }

    private static HBox reportHeader(String reportTitle, String printDate) {
        HBox header = new HBox(12);
        header.setAlignment(Pos.CENTER_LEFT);
        if (!reportTitle.isEmpty()) {
            Label title = new Label(reportTitle);
            title.setFont(Font.font(16));
            title.setStyle("-fx-font-weight: bold; -fx-text-fill: black;");
            title.setWrapText(true);
            title.setMinWidth(0);
            title.setMaxWidth(Double.MAX_VALUE);
            title.setMinHeight(Region.USE_PREF_SIZE);
            HBox.setHgrow(title, Priority.ALWAYS);
            header.getChildren().add(title);
        } else {
            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);
            header.getChildren().add(spacer);
        }
        if (!printDate.isEmpty()) {
            Label date = new Label(printDate);
            date.setStyle("-fx-text-fill: black;");
            date.setMinWidth(Region.USE_PREF_SIZE);
            header.getChildren().add(date);
        }
        return header;
    }

    // Measure the same header that will be printed, using the neutral CSS
    // environment of the fixed-origin rendering path. Reserve its wrapped
    // height before paginating record and summary bodies.
    private static double headerReserve(String reportTitle, String printDate, PrintArea area) {
        if (reportTitle.isEmpty() && printDate.isEmpty()) {
            return 0;
        }
        HBox header = reportHeader(reportTitle, printDate);
        Group host = new Group(header);
        new Scene(host);
        header.applyCss();
        double height = header.prefHeight(Math.max(1, area.width() - 8));
        host.getChildren().clear();
        return Math.max(HEADER_RESERVE, Math.ceil(height) + 8);
    }

    private static BorderPane page(Node body, PrintOptions options, String reportTitle, String printDate,
                                   int pageNumber, int pageCount, PrintArea area) {
        BorderPane page = new BorderPane();
        page.setPrefSize(area.width(), area.height());
        page.setMinSize(area.width(), area.height());
        page.setMaxSize(area.width(), area.height());
        page.setPadding(new Insets(4));
        page.setStyle("-fx-background-color: white; -fx-text-fill: black;");

        if (!reportTitle.isEmpty() || !printDate.isEmpty()) {
            HBox header = reportHeader(reportTitle, printDate);
            page.setTop(header);
            BorderPane.setMargin(header, new Insets(0, 0, 8, 0));
        }
        page.setCenter(body);
        if (body instanceof GridPane) {
            BorderPane.setAlignment(body, Pos.TOP_LEFT);
        }
        if (options.showPageNumbers()) {
            Label footer = new Label("Page " + pageNumber + " of " + pageCount);
            footer.setMaxWidth(Double.MAX_VALUE);
            footer.setAlignment(Pos.CENTER);
            footer.setStyle("-fx-text-fill: black;");
            page.setBottom(footer);
            BorderPane.setMargin(footer, new Insets(8, 0, 0, 0));
        }
        return page;
    }

    static Label tableCell(String text, boolean heading) {
        Label label = cell(text, heading);
        // Let every cell grow to the GridPane row's resolved height. The tallest
        // wrapped value determines that row height, so all right/bottom borders
        // extend continuously through the same full row.
        label.setMaxHeight(Double.MAX_VALUE);
        GridPane.setFillHeight(label, true);
        GridPane.setFillWidth(label, true);
        label.setStyle(label.getStyle()
                + "-fx-border-color: #9aa7b4; -fx-border-width: 0 1 1 0;");
        return label;
    }

    private static Label cell(String text, boolean heading) {
        Label label = new Label(text == null ? "" : text);
        label.setWrapText(true);
        label.setMaxWidth(Double.MAX_VALUE);
        label.setMinHeight(24);
        label.setPadding(new Insets(4, 6, 4, 6));
        label.setStyle("-fx-text-fill: black;" + (heading
                ? "-fx-font-weight: bold; -fx-background-color: #e9eef3;"
                : "-fx-background-color: white;"));
        return label;
    }

    record PrintArea(double width, double height) {
    }
}
