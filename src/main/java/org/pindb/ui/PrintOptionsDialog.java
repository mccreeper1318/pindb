package org.pindb.ui;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.stage.Window;
import org.pindb.db.DatabaseService;
import org.pindb.model.FieldDefinition;
import org.pindb.model.PrintArrangement;
import org.pindb.model.PrintOptions;
import org.pindb.service.SettingsService;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class PrintOptionsDialog extends Dialog<PrintOptions> {
    private static final int MIN_WIDTH_WEIGHT = 1;
    private static final int MAX_WIDTH_WEIGHT = 10;

    public PrintOptionsDialog(Window owner, SettingsService settings, DatabaseService database,
                              List<FieldDefinition> fields) {
        this(owner, settings, database, fields, null);
    }

    public PrintOptionsDialog(Window owner, SettingsService settings, DatabaseService database,
                              List<FieldDefinition> fields, PrintOptions initial) {
        initOwner(owner);
        setTitle("Print Database");
        setHeaderText("Choose formatting, field selection, order, and relative column widths before previewing");
        ButtonType print = new ButtonType("Continue", ButtonBar.ButtonData.OK_DONE);
        getDialogPane().getButtonTypes().addAll(print, ButtonType.CANCEL);

        ComboBox<PrintArrangement> arrangement = new ComboBox<>(
                FXCollections.observableArrayList(PrintArrangement.values()));
        arrangement.setValue(initial == null
                ? parseArrangement(database.getMeta("print_layout", "COLUMNS"))
                : initial.arrangement());
        arrangement.setMaxWidth(Double.MAX_VALUE);

        ComboBox<String> orientation = new ComboBox<>(
                FXCollections.observableArrayList("Portrait", "Landscape"));
        orientation.setValue(initial == null
                ? ("LANDSCAPE".equalsIgnoreCase(database.getMeta("print_orientation", "LANDSCAPE"))
                        ? "Landscape" : "Portrait")
                : (initial.landscape() ? "Landscape" : "Portrait"));
        orientation.setMaxWidth(Double.MAX_VALUE);

        CheckBox databaseName = new CheckBox("Report title in header");
        databaseName.setSelected(initial == null || initial.showDatabaseName());
        TextField reportTitle = new TextField(initial == null ? "" : initial.reportTitle());
        reportTitle.setId("custom-report-title");
        reportTitle.setPromptText("Leave blank to use the database name");
        reportTitle.setMaxWidth(Double.MAX_VALUE);
        reportTitle.setTextFormatter(new TextFormatter<String>(change ->
                change.getControlNewText().length() <= PrintOptions.MAX_REPORT_TITLE_LENGTH ? change : null));
        reportTitle.disableProperty().bind(databaseName.selectedProperty().not());
        Label reportTitleHelp = new Label("Optional title, up to " + PrintOptions.MAX_REPORT_TITLE_LENGTH
                + " characters. This does not rename the database.");
        reportTitleHelp.setWrapText(true);
        reportTitleHelp.getStyleClass().add("muted-label");
        CheckBox printDate = new CheckBox("Print date in header");
        printDate.setSelected(initial == null || initial.showPrintDate());
        CheckBox pageNumbers = new CheckBox("Page numbers");
        pageNumbers.setSelected(initial == null || initial.showPageNumbers());
        CheckBox repeatHeadings = new CheckBox("Repeat field headings on every page");
        repeatHeadings.setSelected(initial == null || initial.repeatHeadings());
        CheckBox summaries = new CheckBox("Include field summaries for visible entries");
        summaries.setSelected(initial == null
                ? Boolean.parseBoolean(database.getMeta("print_summaries", "true"))
                : initial.includeSummaries());

        ObservableList<FieldDefinition> printFields = FXCollections.observableArrayList(
                printFieldOrder(fields, initial));
        Set<Long> selectedFieldIds = new HashSet<>();
        Map<Long, Integer> widthWeights = new LinkedHashMap<>();
        for (FieldDefinition field : fields) {
            boolean selected = initial == null || initial.fieldIds().contains(field.id());
            if (selected) {
                selectedFieldIds.add(field.id());
            }
            double configured = initial == null ? 1.0 : initial.columnWidthWeight(field.id());
            widthWeights.put(field.id(), clampWidthWeight((int) Math.round(configured)));
        }

        ListView<FieldDefinition> fieldList = new ListView<>(printFields);
        fieldList.setPrefHeight(230);
        fieldList.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(FieldDefinition field, boolean empty) {
                super.updateItem(field, empty);
                if (empty || field == null) {
                    setText(null);
                    setGraphic(null);
                    return;
                }

                CheckBox check = new CheckBox(field.name());
                check.setSelected(selectedFieldIds.contains(field.id()));
                check.setMaxWidth(Double.MAX_VALUE);

                Spinner<Integer> width = new Spinner<>(
                        MIN_WIDTH_WEIGHT, MAX_WIDTH_WEIGHT,
                        widthWeights.getOrDefault(field.id(), MIN_WIDTH_WEIGHT));
                width.setEditable(false);
                width.setPrefWidth(82);
                width.setDisable(!check.isSelected());
                width.valueProperty().addListener((observable, oldValue, newValue) ->
                        widthWeights.put(field.id(), newValue));

                check.setOnAction(event -> {
                    if (check.isSelected()) {
                        selectedFieldIds.add(field.id());
                    } else {
                        selectedFieldIds.remove(field.id());
                    }
                    width.setDisable(!check.isSelected());
                });

                Region spacer = new Region();
                HBox.setHgrow(spacer, Priority.ALWAYS);
                Label widthLabel = new Label("Width:");
                HBox row = new HBox(8, check, spacer, widthLabel, width);
                row.setAlignment(Pos.CENTER_LEFT);

                setText(null);
                setGraphic(row);
            }
        });

        Button moveUp = new Button("Move Up");
        Button moveDown = new Button("Move Down");
        moveUp.setOnAction(event -> moveSelectedField(fieldList, -1));
        moveDown.setOnAction(event -> moveSelectedField(fieldList, 1));
        Runnable updateMoveButtons = () -> {
            int index = fieldList.getSelectionModel().getSelectedIndex();
            moveUp.setDisable(index <= 0);
            moveDown.setDisable(index < 0 || index >= printFields.size() - 1);
        };
        fieldList.getSelectionModel().selectedIndexProperty()
                .addListener((observable, oldValue, newValue) -> updateMoveButtons.run());
        printFields.addListener((javafx.collections.ListChangeListener<FieldDefinition>) change ->
                updateMoveButtons.run());
        updateMoveButtons.run();

        Label orderHelp = new Label(
                "Check fields to include and move them into report order. Width is relative: "
                        + "a field set to 2 receives about twice the horizontal share of a field set to 1. "
                        + "PinDB scales the result to the printable page width.");
        orderHelp.setWrapText(true);

        HBox orderButtons = new HBox(8, moveUp, moveDown);
        orderButtons.setAlignment(Pos.CENTER_LEFT);

        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(12);
        grid.setPadding(new Insets(8));
        grid.add(new Label("Arrangement:"), 0, 0);
        grid.add(arrangement, 1, 0);
        grid.add(new Label("Orientation:"), 0, 1);
        grid.add(orientation, 1, 1);
        grid.add(databaseName, 0, 2, 2, 1);
        Label reportTitleLabel = new Label("Custom title:");
        reportTitleLabel.setLabelFor(reportTitle);
        grid.add(reportTitleLabel, 0, 3);
        grid.add(reportTitle, 1, 3);
        grid.add(reportTitleHelp, 0, 4, 2, 1);
        grid.add(printDate, 0, 5, 2, 1);
        grid.add(pageNumbers, 0, 6, 2, 1);
        grid.add(repeatHeadings, 0, 7, 2, 1);
        grid.add(summaries, 0, 8, 2, 1);
        grid.add(new Label("Fields to print:"), 0, 9, 2, 1);
        grid.add(orderHelp, 0, 10, 2, 1);
        grid.add(fieldList, 0, 11, 2, 1);
        grid.add(orderButtons, 0, 12, 2, 1);
        GridPane.setHgrow(reportTitle, Priority.ALWAYS);
        GridPane.setHgrow(fieldList, Priority.ALWAYS);
        getDialogPane().setContent(grid);
        getDialogPane().setPrefWidth(680);

        setResultConverter(button -> {
            if (button != print) {
                return null;
            }
            List<Long> chosen = printFields.stream()
                    .map(FieldDefinition::id)
                    .filter(selectedFieldIds::contains)
                    .toList();
            if (chosen.isEmpty()) {
                UiUtil.warning(owner, "No Fields Selected", "Select at least one field to print.");
                return null;
            }

            Map<Long, Double> chosenWidths = new LinkedHashMap<>();
            for (Long fieldId : chosen) {
                chosenWidths.put(fieldId, widthWeights.getOrDefault(fieldId, MIN_WIDTH_WEIGHT).doubleValue());
            }

            PrintArrangement selected = arrangement.getValue() == null
                    ? PrintArrangement.COLUMNS : arrangement.getValue();
            boolean landscape = "Landscape".equals(orientation.getValue());
            database.setMeta("print_layout", selected.name());
            database.setMeta("print_orientation", landscape ? "LANDSCAPE" : "PORTRAIT");
            database.setMeta("print_summaries", Boolean.toString(summaries.isSelected()));
            return new PrintOptions(selected, landscape, databaseName.isSelected(), printDate.isSelected(),
                    pageNumbers.isSelected(), repeatHeadings.isSelected(), summaries.isSelected(),
                    chosen, chosenWidths, reportTitle.getText());
        });
        getDialogPane().sceneProperty().addListener((observable, oldScene, newScene) -> {
            if (newScene != null) {
                UiUtil.applyStyles(newScene, settings);
            }
        });
    }

    static List<FieldDefinition> printFieldOrder(List<FieldDefinition> fields, PrintOptions initial) {
        if (initial == null || initial.fieldIds().isEmpty()) {
            return List.copyOf(fields);
        }

        Map<Long, FieldDefinition> byId = new LinkedHashMap<>();
        fields.forEach(field -> byId.put(field.id(), field));

        List<FieldDefinition> ordered = new ArrayList<>(fields.size());
        Set<Long> added = new HashSet<>();
        for (Long fieldId : initial.fieldIds()) {
            FieldDefinition field = byId.get(fieldId);
            if (field != null && added.add(fieldId)) {
                ordered.add(field);
            }
        }
        for (FieldDefinition field : fields) {
            if (added.add(field.id())) {
                ordered.add(field);
            }
        }
        return List.copyOf(ordered);
    }

    static int clampWidthWeight(int weight) {
        return Math.max(MIN_WIDTH_WEIGHT, Math.min(MAX_WIDTH_WEIGHT, weight));
    }

    private static void moveSelectedField(ListView<FieldDefinition> fieldList, int offset) {
        int from = fieldList.getSelectionModel().getSelectedIndex();
        int to = from + offset;
        if (from < 0 || to < 0 || to >= fieldList.getItems().size()) {
            return;
        }
        FieldDefinition field = fieldList.getItems().remove(from);
        fieldList.getItems().add(to, field);
        fieldList.getSelectionModel().select(to);
        fieldList.scrollTo(to);
    }

    private static PrintArrangement parseArrangement(String value) {
        try {
            return PrintArrangement.valueOf(value);
        } catch (RuntimeException exception) {
            return PrintArrangement.COLUMNS;
        }
    }
}
