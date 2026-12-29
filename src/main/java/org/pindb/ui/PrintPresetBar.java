package org.pindb.ui;

import javafx.beans.binding.BooleanBinding;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextInputDialog;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import org.pindb.db.DatabaseException;
import org.pindb.db.DatabaseService;
import org.pindb.model.PrintOptions;
import org.pindb.model.PrintPreset;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

final class PrintPresetBar extends VBox {
    private final DatabaseService database;
    private final ComboBox<String> names = new ComboBox<>();
    private final Label notice = new Label();

    PrintPresetBar(DatabaseService database, Supplier<PrintOptions> current,
                   Consumer<PrintOptions> apply, BooleanBinding invalid) {
        super(6);
        this.database = database;
        Label label = new Label("Print preset:");
        label.setLabelFor(names);
        names.setId("print-preset");
        names.setPromptText("Choose a preset");
        names.setMaxWidth(Double.MAX_VALUE);
        names.setPrefWidth(140);
        names.setMinWidth(90);
        HBox.setHgrow(names, Priority.ALWAYS);
        names.valueProperty().addListener((o, oldName, newName) -> notice.setText(""));

        Button load = new Button("Load");
        load.setId("print-preset-load");
        Button save = new Button("Save As…");
        Button update = new Button("Update");
        Button rename = new Button("Rename…");
        Button delete = new Button("Delete");
        delete.getStyleClass().add("danger");
        var noSelection = names.valueProperty().isNull();
        load.disableProperty().bind(noSelection);
        save.disableProperty().bind(invalid);
        update.disableProperty().bind(noSelection.or(invalid));
        rename.disableProperty().bind(noSelection);
        delete.disableProperty().bind(noSelection);

        load.setOnAction(event -> attempt(() -> {
            PrintPreset preset = database.loadPrintPreset(names.getValue());
            apply.accept(preset.options());
            if (!preset.warnings().isEmpty()) {
                notice.setText(String.join(" ", preset.warnings()) + " Review the settings and choose Update "
                        + "to save changes, or Delete to remove the preset.");
            }
        }));
        save.setOnAction(event -> prompt("Save Print Preset", "",
                name -> database.createPrintPreset(name, current.get())));
        rename.setOnAction(event -> prompt("Rename Print Preset", names.getValue(),
                name -> database.renamePrintPreset(names.getValue(), name)));
        update.setOnAction(event -> {
            String name = names.getValue();
            if (UiUtil.confirm(getScene().getWindow(), "Update Print Preset",
                    "Replace “" + name + "” with the current print settings?")) {
                attempt(() -> database.updatePrintPreset(name, current.get()));
            }
        });
        delete.setOnAction(event -> {
            String name = names.getValue();
            if (UiUtil.confirm(getScene().getWindow(), "Delete Print Preset",
                    "Delete the print preset “" + name + "”?")) {
                attempt(() -> {
                    database.deletePrintPreset(name);
                    reload(null);
                });
            }
        });

        notice.setId("print-preset-notice");
        notice.setWrapText(true);
        notice.getStyleClass().add("error-label");
        notice.visibleProperty().bind(notice.textProperty().isNotEmpty());
        notice.managedProperty().bind(notice.visibleProperty());
        label.setMinWidth(Region.USE_PREF_SIZE);
        for (Button action : List.of(load, save, update, rename, delete)) {
            action.setMinWidth(Region.USE_PREF_SIZE);
        }
        HBox row = new HBox(6, label, names, load, save, update, rename, delete);
        row.setAlignment(Pos.CENTER_LEFT);
        getChildren().addAll(row, notice);
        attempt(() -> reload(null));
    }

    private void prompt(String title, String initial, Function<String, String> save) {
        TextInputDialog dialog = new TextInputDialog(initial);
        dialog.initOwner(getScene().getWindow());
        dialog.setTitle(title);
        dialog.setHeaderText("Name this print preset for the current database.");
        dialog.setContentText("Name:");
        dialog.getDialogPane().getStylesheets().setAll(getScene().getStylesheets());
        dialog.showAndWait().ifPresent(name -> attempt(() -> reload(save.apply(name))));
    }

    private void reload(String selected) {
        names.getItems().setAll(database.printPresetNames());
        names.setValue(selected);
    }

    private void attempt(Runnable action) {
        notice.setText("");
        try {
            action.run();
        } catch (DatabaseException exception) {
            notice.setText(exception.getMessage());
        }
    }
}
