package org.pindb.ui;

import javafx.beans.binding.Bindings;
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
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Window;
import org.pindb.db.DatabaseService;
import org.pindb.model.FieldDefinition;
import org.pindb.model.FieldType;
import org.pindb.model.PrintArrangement;
import org.pindb.model.PrintOptions;
import org.pindb.model.PrintMargins;
import org.pindb.service.SettingsService;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.math.BigDecimal;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;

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
        setHeaderText("Choose formatting, page margins, grouping, and fields before previewing");
        setResizable(true);
        ButtonType print = new ButtonType("Continue", ButtonBar.ButtonData.OK_DONE);
        getDialogPane().getButtonTypes().addAll(print, ButtonType.CANCEL);

        ComboBox<PrintArrangement> arrangement = new ComboBox<>(
                FXCollections.observableArrayList(PrintArrangement.values()));
        arrangement.setMaxWidth(Double.MAX_VALUE);

        ComboBox<String> orientation = new ComboBox<>(
                FXCollections.observableArrayList("Portrait", "Landscape"));
        orientation.setMaxWidth(Double.MAX_VALUE);

        ComboBox<String> marginPreset = new ComboBox<>(FXCollections.observableArrayList(
                "Narrow (0.5 in)", "Normal (1 in)", "Wide (1.5 in)", "Custom"));
        marginPreset.setId("print-margin-preset");
        marginPreset.setMaxWidth(Double.MAX_VALUE);
        TextField topMargin = marginInput("print-margin-top");
        TextField bottomMargin = marginInput("print-margin-bottom");
        TextField leftMargin = marginInput("print-margin-left");
        TextField rightMargin = marginInput("print-margin-right");
        List<TextField> marginInputs = List.of(topMargin, bottomMargin, leftMargin, rightMargin);
        Label marginHelp = new Label("Margins are in inches. Printer minimums may increase them; preview shows the effective margins.");
        marginHelp.setWrapText(true);
        marginHelp.getStyleClass().add("muted-label");
        Label marginError = new Label();
        marginError.setWrapText(true);
        marginError.setVisible(false);
        marginError.managedProperty().bind(marginError.visibleProperty());
        boolean[] updatingMargins = {false};
        Runnable syncMargins = () -> {
            if (updatingMargins[0]) return;
            updatingMargins[0] = true;
            try {
                PrintMargins value = readMargins(marginInputs);
                marginPreset.setValue(presetFor(value));
                marginError.setVisible(false);
            } catch (IllegalArgumentException exception) {
                marginPreset.setValue("Custom");
                marginError.setText("Enter a non-negative number for each margin.");
                marginError.setVisible(true);
            } finally {
                updatingMargins[0] = false;
            }
        };
        Consumer<PrintMargins> setMargins = margins -> {
            updatingMargins[0] = true;
            try {
                topMargin.setText(inchesText(margins.top()));
                bottomMargin.setText(inchesText(margins.bottom()));
                leftMargin.setText(inchesText(margins.left()));
                rightMargin.setText(inchesText(margins.right()));
            } finally {
                updatingMargins[0] = false;
            }
            syncMargins.run();
        };
        marginPreset.valueProperty().addListener((observable, oldValue, newValue) -> {
            if (updatingMargins[0]) return;
            PrintMargins preset = switch (newValue == null ? "Custom" : newValue) {
                case "Narrow (0.5 in)" -> PrintMargins.NARROW;
                case "Normal (1 in)" -> PrintMargins.NORMAL;
                case "Wide (1.5 in)" -> PrintMargins.WIDE;
                default -> null;
            };
            if (preset != null) setMargins.accept(preset);
        });
        marginInputs.forEach(input -> input.textProperty().addListener((o, oldValue, newValue) -> syncMargins.run()));
        HBox marginRow = new HBox(8);
        marginRow.setAlignment(Pos.CENTER_LEFT);
        String[] marginNames = {"Top", "Bottom", "Left", "Right"};
        for (int i = 0; i < marginInputs.size(); i++) {
            Label label = new Label(marginNames[i]);
            label.setLabelFor(marginInputs.get(i));
            marginRow.getChildren().addAll(label, marginInputs.get(i));
        }

        CheckBox databaseName = new CheckBox("Report title in header");
        TextField reportTitle = new TextField();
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
        CheckBox pageNumbers = new CheckBox("Page numbers");
        CheckBox repeatHeadings = new CheckBox("Repeat field headings on every page");
        CheckBox summaries = new CheckBox("Include field summaries for visible entries");

        List<GroupChoice> groupChoices = groupChoices(fields);
        ComboBox<GroupChoice> groupField = new ComboBox<>(FXCollections.observableArrayList(groupChoices));
        groupField.setId("print-group-field");
        groupField.setMaxWidth(Double.MAX_VALUE);
        CheckBox groupSummaries = new CheckBox("Include group subtotals / summaries");
        groupSummaries.setId("print-group-summaries");
        Runnable updateGroupSummaries = () -> {
            boolean grouped = groupField.getValue() != null && groupField.getValue().fieldId() != null;
            if (!grouped) groupSummaries.setSelected(false);
            groupSummaries.setDisable(!grouped);
        };
        groupField.valueProperty().addListener((observable, oldValue, newValue) -> updateGroupSummaries.run());
        updateGroupSummaries.run();
        Label groupHelp = new Label("Groups follow the first occurrence of each value in the visible records. "
                + "Records keep their current order within each group. Subtotals use the selected fields' summary settings.");
        groupHelp.setWrapText(true);
        groupHelp.getStyleClass().add("muted-label");

        ObservableList<FieldDefinition> printFields = FXCollections.observableArrayList();
        var selectedFieldIds = FXCollections.<Long>observableSet();
        Map<Long, Integer> widthWeights = new LinkedHashMap<>();
        var invalid = Bindings.isEmpty(selectedFieldIds).or(marginError.visibleProperty());
        getDialogPane().lookupButton(print).disableProperty().bind(invalid);

        ListView<FieldDefinition> fieldList = new ListView<>(printFields);
        fieldList.setPrefHeight(185);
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
        grid.setVgap(8);
        grid.add(new Label("Arrangement:"), 0, 0);
        grid.add(arrangement, 1, 0);
        grid.add(new Label("Orientation:"), 0, 1);
        grid.add(orientation, 1, 1);
        grid.add(new Label("Page margins:"), 0, 2);
        grid.add(marginPreset, 1, 2);
        grid.add(marginRow, 0, 3, 2, 1);
        grid.add(marginHelp, 0, 4, 2, 1);
        grid.add(marginError, 0, 5, 2, 1);
        grid.add(databaseName, 0, 6, 2, 1);
        Label reportTitleLabel = new Label("Custom title:");
        reportTitleLabel.setLabelFor(reportTitle);
        grid.add(reportTitleLabel, 0, 7);
        grid.add(reportTitle, 1, 7);
        grid.add(reportTitleHelp, 0, 8, 2, 1);
        grid.add(printDate, 0, 9, 2, 1);
        grid.add(pageNumbers, 0, 10, 2, 1);
        grid.add(repeatHeadings, 0, 11, 2, 1);
        grid.add(summaries, 0, 12, 2, 1);
        Label groupLabel = new Label("Group by:");
        groupLabel.setLabelFor(groupField);
        grid.add(groupLabel, 0, 13);
        grid.add(groupField, 1, 13);
        grid.add(groupSummaries, 0, 14, 2, 1);
        grid.add(groupHelp, 0, 15, 2, 1);
        grid.add(new Label("Fields to print:"), 0, 16, 2, 1);
        grid.add(orderHelp, 0, 17, 2, 1);
        grid.add(fieldList, 0, 18, 2, 1);
        grid.add(orderButtons, 0, 19, 2, 1);
        GridPane.setHgrow(reportTitle, Priority.ALWAYS);
        GridPane.setHgrow(fieldList, Priority.ALWAYS);

        Consumer<PrintOptions> apply = options -> {
            arrangement.setValue(options.arrangement());
            orientation.setValue(options.landscape() ? "Landscape" : "Portrait");
            setMargins.accept(options.margins());
            databaseName.setSelected(options.showDatabaseName());
            reportTitle.setText(options.reportTitle());
            printDate.setSelected(options.showPrintDate());
            pageNumbers.setSelected(options.showPageNumbers());
            repeatHeadings.setSelected(options.repeatHeadings());
            summaries.setSelected(options.includeSummaries());
            groupField.setValue(groupChoices.stream()
                    .filter(choice -> java.util.Objects.equals(choice.fieldId(), options.groupFieldId()))
                    .findFirst().orElse(groupChoices.getFirst()));
            groupSummaries.setSelected(options.includeGroupSummaries() && groupField.getValue().fieldId() != null);

            selectedFieldIds.clear();
            widthWeights.clear();
            Set<Long> selected = new HashSet<>(options.fieldIds());
            for (FieldDefinition field : fields) {
                if (selected.contains(field.id())) selectedFieldIds.add(field.id());
                int width = (int) Math.round(options.columnWidthWeight(field.id()));
                widthWeights.put(field.id(), clampWidthWeight(width));
            }
            printFields.setAll(printFieldOrder(fields, options));
            fieldList.getSelectionModel().clearSelection();
            fieldList.refresh();
        };
        apply.accept(initial == null ? defaults(database, fields) : initial);

        Supplier<PrintOptions> current = () -> {
            List<Long> chosen = printFields.stream()
                    .map(FieldDefinition::id)
                    .filter(selectedFieldIds::contains)
                    .toList();
            Map<Long, Double> chosenWidths = new LinkedHashMap<>();
            for (Long fieldId : chosen) {
                chosenWidths.put(fieldId, widthWeights.getOrDefault(fieldId, MIN_WIDTH_WEIGHT).doubleValue());
            }

            PrintMargins margins = readMargins(marginInputs);
            PrintArrangement selected = arrangement.getValue() == null
                    ? PrintArrangement.COLUMNS : arrangement.getValue();
            boolean landscape = "Landscape".equals(orientation.getValue());
            return new PrintOptions(selected, landscape, databaseName.isSelected(), printDate.isSelected(),
                    pageNumbers.isSelected(), repeatHeadings.isSelected(), summaries.isSelected(),
                    chosen, chosenWidths, reportTitle.getText(), margins,
                    groupField.getValue() == null ? null : groupField.getValue().fieldId(),
                    groupSummaries.isSelected());
        };

        Label noFields = new Label("Select at least one field to print or save a preset.");
        noFields.visibleProperty().bind(Bindings.isEmpty(selectedFieldIds));
        noFields.managedProperty().bind(noFields.visibleProperty());
        grid.add(noFields, 0, 20, 2, 1);
        PrintPresetBar presets = new PrintPresetBar(database, current, apply, invalid);
        VBox content = new VBox(8, presets, grid);
        content.setPadding(new Insets(8));
        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.setPrefViewportHeight(580);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        getDialogPane().setContent(scroll);
        getDialogPane().setPrefWidth(680);

        setResultConverter(button -> {
            if (button != print || invalid.get()) return null;
            PrintOptions options = current.get();
            database.setMeta("print_layout", options.arrangement().name());
            database.setMeta("print_orientation", options.landscape() ? "LANDSCAPE" : "PORTRAIT");
            database.setMeta("print_summaries", Boolean.toString(options.includeSummaries()));
            return options;
        });
        getDialogPane().sceneProperty().addListener((observable, oldScene, newScene) -> {
            if (newScene != null) {
                UiUtil.applyStyles(newScene, settings);
            }
        });
    }

    private static PrintOptions defaults(DatabaseService database, List<FieldDefinition> fields) {
        return new PrintOptions(parseArrangement(database.getMeta("print_layout", "COLUMNS")),
                "LANDSCAPE".equalsIgnoreCase(database.getMeta("print_orientation", "LANDSCAPE")),
                true, true, true, true, Boolean.parseBoolean(database.getMeta("print_summaries", "true")),
                fields.stream().map(FieldDefinition::id).toList());
    }

    // Document values are storage references, not useful report group keys.
    static List<GroupChoice> groupChoices(List<FieldDefinition> fields) {
        List<GroupChoice> choices = new ArrayList<>();
        choices.add(new GroupChoice(null, "None"));
        fields.stream().filter(field -> field.type() != FieldType.DOCUMENT)
                .forEach(field -> choices.add(new GroupChoice(field.id(), field.name())));
        return List.copyOf(choices);
    }

    record GroupChoice(Long fieldId, String label) {
        @Override
        public String toString() {
            return label;
        }
    }

    private static TextField marginInput(String id) {
        TextField input = new TextField();
        input.setId(id);
        input.setPrefColumnCount(4);
        input.setMaxWidth(78);
        input.setAccessibleText(id.replace("print-margin-", "") + " margin in inches");
        return input;
    }

    private static String inchesText(double points) {
        return BigDecimal.valueOf(points / PrintMargins.POINTS_PER_INCH)
                .stripTrailingZeros().toPlainString();
    }

    static PrintMargins parseMargins(List<String> values) {
        if (values.size() != 4) throw new IllegalArgumentException("Four margins are required.");
        double[] inches = new double[4];
        for (int i = 0; i < inches.length; i++) {
            String text = values.get(i).strip();
            if (!text.matches("(?:[0-9]+(?:\\.[0-9]*)?|\\.[0-9]+)")) {
                throw new IllegalArgumentException("Invalid margin.");
            }
            inches[i] = Double.parseDouble(text);
        }
        return PrintMargins.fromInches(inches[0], inches[1], inches[2], inches[3]);
    }

    private static PrintMargins readMargins(List<TextField> inputs) {
        return parseMargins(inputs.stream().map(TextField::getText).toList());
    }

    static String presetFor(PrintMargins margins) {
        if (PrintMargins.NARROW.equals(margins)) return "Narrow (0.5 in)";
        if (PrintMargins.NORMAL.equals(margins)) return "Normal (1 in)";
        if (PrintMargins.WIDE.equals(margins)) return "Wide (1.5 in)";
        return "Custom";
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
