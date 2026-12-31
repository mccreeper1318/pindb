package org.pindb.ui;

import javafx.application.ColorScheme;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.css.PseudoClass;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckMenuItem;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.scene.control.skin.ComboBoxListViewSkin;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.paint.Paint;
import javafx.stage.PopupWindow;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.pindb.service.SettingsService.Theme;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "PINDB_RUN_JAVAFX_TESTS", matches = "true")
class DropdownThemeUiTest {
    private static final String BASE = stylesheet("app.css");
    private static final String DARK = stylesheet("dark.css");
    private static final PseudoClass FOCUSED = PseudoClass.getPseudoClass("focused");
    private static final PseudoClass HOVER = PseudoClass.getPseudoClass("hover");

    @BeforeAll
    static void startJavaFx() throws Exception {
        CountDownLatch ready = new CountDownLatch(1);
        Runnable initialize = () -> {
            Platform.setImplicitExit(false);
            ready.countDown();
        };
        try {
            Platform.startup(initialize);
        } catch (IllegalStateException alreadyStarted) {
            Platform.runLater(initialize);
        }
        assertTrue(ready.await(10, TimeUnit.SECONDS));
    }

    @AfterAll
    static void stopJavaFx() {
        Platform.exit();
    }

    @Test
    void systemThemeTracksDesktopChangesInOpenWindowsAndDialogs() throws Exception {
        runOnFxThread(() -> {
            Stage stage = new Stage();
            Label label = new Label("PinDB");
            Scene scene = new Scene(new VBox(label), 360, 200);
            stage.setScene(scene);
            // Override the scene's platform preference to simulate both desktops in CI.
            scene.getPreferences().setColorScheme(ColorScheme.DARK);
            UiUtil.applyTheme(scene, Theme.SYSTEM);
            assertEquals(List.of(BASE, DARK), scene.getStylesheets());
            Dialog<Void> dialog = new Dialog<>();
            dialog.initOwner(stage);
            dialog.getDialogPane().getButtonTypes().add(ButtonType.CANCEL);
            try {
                stage.show();
                dialog.show();
                for (ColorScheme scheme : List.of(ColorScheme.DARK, ColorScheme.LIGHT, ColorScheme.DARK)) {
                    scene.getPreferences().setColorScheme(scheme);
                    scene.getRoot().applyCss();
                    boolean dark = scheme == ColorScheme.DARK;
                    assertEquals(Color.web(dark ? "#e5edf5" : "#172033"), label.getTextFill());
                    assertEquals(dark ? List.of(BASE, DARK) : List.of(BASE), scene.getStylesheets());
                    assertEquals(scene.getStylesheets(), dialog.getDialogPane().getScene().getStylesheets());
                }
            } finally {
                dialog.close();
                stage.close();
            }
        });
    }

    @Test
    void explicitThemesStayFixedUntilSystemIsSelectedAgain() throws Exception {
        runOnFxThread(() -> {
            Scene scene = new Scene(new VBox());
            UiUtil.applyTheme(scene, Theme.SYSTEM);
            UiUtil.applyTheme(scene, Theme.SYSTEM);
            UiUtil.applyTheme(scene, Theme.LIGHT);
            scene.getPreferences().setColorScheme(ColorScheme.LIGHT);
            scene.getPreferences().setColorScheme(ColorScheme.DARK);
            assertEquals(List.of(BASE), scene.getStylesheets());

            UiUtil.applyTheme(scene, Theme.DARK);
            scene.getPreferences().setColorScheme(ColorScheme.LIGHT);
            assertEquals(List.of(BASE, DARK), scene.getStylesheets());

            UiUtil.applyTheme(scene, Theme.SYSTEM);
            assertEquals(List.of(BASE), scene.getStylesheets());
            scene.getPreferences().setColorScheme(ColorScheme.DARK);
            assertEquals(List.of(BASE, DARK), scene.getStylesheets());
        });
    }

    @Test
    void menuButtonsAndComboBoxesKeepReadableTextInBothThemes() throws Exception {
        runOnFxThread(() -> {
            MenuItem normal = new MenuItem("Open view");
            MenuItem unavailable = new MenuItem("Unavailable");
            unavailable.setDisable(true);
            CheckMenuItem checked = new CheckMenuItem("Checked view");
            checked.setSelected(true);
            MenuButton menu = new MenuButton("Saved Views", null, normal, unavailable, checked);
            MenuButton templates = new MenuButton("Database Templates", null, new MenuItem("Inventory"));
            ComboBox<String> combo = new ComboBox<>(FXCollections.observableArrayList("Portrait", "Landscape"));
            combo.setValue("Portrait");
            VBox root = new VBox(10, menu, templates, combo);
            Scene scene = new Scene(root, 520, 360);
            Stage stage = new Stage();
            try {
                stage.setScene(scene);
                stage.show();
                for (boolean dark : new boolean[]{false, true, false}) {
                    applyTheme(scene, dark);
                    root.applyCss();
                    root.layout();
                    Color surface = Color.web(dark ? "#182235" : "#ffffff");
                    Color foreground = Color.web(dark ? "#e5edf5" : "#172033");
                    Color muted = Color.web(dark ? "#a9b6c6" : "#5f6f82");
                    for (MenuButton button : new MenuButton[]{menu, templates}) {
                        button.pseudoClassStateChanged(HOVER, false);
                        button.applyCss();
                        assertEquals(surface, background(button), "Closed dropdown background");
                        Label label = (Label) button.lookup(".label");
                        assertEquals(foreground, label.getTextFill(), "Closed dropdown label");
                        assertContrast(label.getTextFill(), background(button));
                    }
                    menu.setDisable(true);
                    menu.applyCss();
                    Label disabledLabel = (Label) menu.lookup(".label");
                    assertEquals(muted, disabledLabel.getTextFill());
                    assertContrast(disabledLabel.getTextFill(), background(menu));
                    menu.setDisable(false);
                    menu.applyCss();

                    menu.show();
                    try {
                        Region popup = visiblePopup(".context-menu", stage);
                        Label item = findLabel(popup, "Open view");
                        Region row = ancestorRegion(item, "menu-item");
                        assertEquals(foreground, item.getTextFill());
                        assertContrast(item.getTextFill(), background(row));
                        row.pseudoClassStateChanged(FOCUSED, true);
                        popup.applyCss();
                        assertContrast(item.getTextFill(), background(row));
                        Label disabled = findLabel(popup, "Unavailable");
                        assertEquals(muted, disabled.getTextFill());
                        assertContrast(disabled.getTextFill(), surface);
                        assertContrast(findLabel(popup, "Checked view").getTextFill(), surface);
                    } finally {
                        menu.hide();
                    }

                    ListCell<?> display = displayCell(combo);
                    assertEquals(foreground, display.getTextFill());
                    assertContrast(display.getTextFill(), background(combo));
                    combo.show();
                    try {
                        Region popup = visiblePopup(".list-view", stage);
                        popup.applyCss();
                        popup.layout();
                        ListCell<?> selected = popup.lookupAll(".list-cell").stream()
                                .filter(node -> node instanceof ListCell<?> cell && "Portrait".equals(cell.getText()))
                                .map(node -> (ListCell<?>) node).findFirst().orElseThrow();
                        assertEquals(foreground, selected.getTextFill());
                        assertContrast(selected.getTextFill(), background(selected));
                        selected.pseudoClassStateChanged(HOVER, true);
                        popup.applyCss();
                        assertContrast(selected.getTextFill(), background(selected));
                        combo.getSelectionModel().select("Landscape");
                        assertEquals("Landscape", combo.getValue());
                    } finally {
                        combo.hide();
                        combo.setValue("Portrait");
                    }
                }
            } finally {
                stage.close();
            }
        });
    }

    @Test
    void dropdownsInDialogsAndStandaloneContextMenusUseTheTheme() throws Exception {
        runOnFxThread(() -> {
            Stage stage = new Stage();
            VBox root = new VBox();
            Scene scene = new Scene(root, 480, 320);
            stage.setScene(scene);
            stage.show();
            try {
                for (boolean dark : new boolean[]{false, true}) {
                    applyTheme(scene, dark);
                    Dialog<Void> dialog = new Dialog<>();
                    dialog.initOwner(stage);
                    ComboBox<String> combo = new ComboBox<>(FXCollections.observableArrayList("Columns", "Rows"));
                    combo.setValue("Columns");
                    dialog.getDialogPane().setContent(combo);
                    dialog.getDialogPane().getButtonTypes().add(ButtonType.CANCEL);
                    dialog.show();
                    try {
                        applyTheme(dialog.getDialogPane().getScene(), dark);
                        dialog.getDialogPane().applyCss();
                        dialog.getDialogPane().layout();
                        ListCell<?> display = displayCell(combo);
                        assertContrast(display.getTextFill(), background(combo));
                        combo.show();
                        try {
                            Region popup = visiblePopup(".list-view", dialog.getDialogPane().getScene().getWindow());
                            popup.applyCss();
                            popup.layout();
                            ListCell<?> cell = popup.lookupAll(".list-cell").stream()
                                    .filter(node -> node instanceof ListCell<?> item && "Columns".equals(item.getText()))
                                    .map(node -> (ListCell<?>) node).findFirst().orElseThrow();
                            assertContrast(cell.getTextFill(), background(cell));
                        } finally {
                            combo.hide();
                        }
                    } finally {
                        dialog.close();
                    }

                    ContextMenu context = new ContextMenu(new MenuItem("Edit entry"));
                    context.show(root, stage.getX() + 40, stage.getY() + 80);
                    try {
                        Region popup = visiblePopup(".context-menu", stage);
                        Label label = findLabel(popup, "Edit entry");
                        assertEquals(Color.web(dark ? "#e5edf5" : "#172033"), label.getTextFill());
                        // The ContextMenu CSS bridge is not the painted surface.
                        assertContrast(label.getTextFill(), background(ancestorRegion(label, "menu-item")));
                    } finally {
                        context.hide();
                    }
                }
            } finally {
                stage.close();
            }
        });
    }

    @Test
    void inWindowMenusKeepReadableFocusedAndDisabledLabels() throws Exception {
        runOnFxThread(() -> {
            javafx.scene.control.Menu file = new javafx.scene.control.Menu("File");
            MenuItem enabled = new MenuItem("New Entry");
            MenuItem disabled = new MenuItem("Unavailable");
            disabled.setDisable(true);
            file.getItems().addAll(enabled, disabled);
            InWindowMenuBar menuBar = new InWindowMenuBar(file);
            javafx.scene.layout.StackPane root = new javafx.scene.layout.StackPane(menuBar.bar(), menuBar.overlay());
            Scene scene = new Scene(root, 640, 480);
            menuBar.attach(root, scene);
            Stage stage = new Stage();
            try {
                stage.setScene(scene);
                stage.show();
                for (boolean dark : new boolean[]{false, true}) {
                    applyTheme(scene, dark);
                    root.applyCss();
                    root.layout();
                    javafx.scene.control.Button title = (javafx.scene.control.Button)
                            ((javafx.scene.layout.HBox) menuBar.bar()).getChildren().getFirst();
                    title.fire();
                    root.applyCss();
                    root.layout();
                    Region popup = (Region) root.lookup(".in-window-menu-popup");
                    assertNotNull(popup);
                    Label label = findLabel(popup, "New Entry");
                    Region row = ancestorRegion(label, "in-window-menu-item");
                    row.pseudoClassStateChanged(FOCUSED, true);
                    root.applyCss();
                    assertContrast(label.getTextFill(), background(row));
                    Label unavailable = findLabel(popup, "Unavailable");
                    assertContrast(unavailable.getTextFill(), background(popup));
                    title.fire();
                }
            } finally {
                stage.close();
            }
        });
    }

    private static Region ancestorRegion(Node child, String styleClass) {
        for (Node node = child; node != null; node = node.getParent()) {
            if (node instanceof Region region && region.getStyleClass().contains(styleClass)) {
                return region;
            }
        }
        throw new AssertionError("No ancestor with style class " + styleClass);
    }

    private static ListCell<?> displayCell(ComboBox<?> combo) {
        // Lookup can find a measurement cell instead of the skin's actual
        // button cell. Resolve the display node through the public skin API.
        combo.getScene().getRoot().applyCss();
        combo.getScene().getRoot().layout();
        ComboBoxListViewSkin<?> skin = assertInstanceOf(ComboBoxListViewSkin.class, combo.getSkin());
        ListCell<?> cell = assertInstanceOf(ListCell.class, skin.getDisplayNode());
        assertEquals(combo.getValue(), cell.getItem(), "Test the visible selected value");
        assertNotNull(cell.getParent(), "Display cell must be attached to the control");
        cell.applyCss();
        return cell;
    }

    private static String stylesheet(String name) {
        return Objects.requireNonNull(UiUtil.class.getResource("/org/pindb/app/" + name)).toExternalForm();
    }

    private static void applyTheme(Scene scene, boolean dark) {
        UiUtil.applyTheme(scene, dark ? Theme.DARK : Theme.LIGHT);
    }

    private static Region visiblePopup(String selector, Window owner) {
        for (Window window : Window.getWindows()) {
            if (window instanceof PopupWindow popup && window.isShowing()
                    && popup.getOwnerWindow() == owner) {
                window.getScene().getRoot().applyCss();
                window.getScene().getRoot().layout();
                Node content = window.getScene().getRoot().lookup(selector);
                if (content instanceof Region region) {
                    return region;
                }
            }
        }
        throw new AssertionError("Visible popup not found: " + selector);
    }

    private static Label findLabel(Region root, String text) {
        return root.lookupAll(".label").stream()
                .filter(node -> node instanceof Label label && text.equals(label.getText()))
                .map(Label.class::cast).findFirst().orElseThrow();
    }

    private static Paint background(Region region) {
        assertNotNull(region.getBackground(), "No background for " + region);
        assertFalse(region.getBackground().getFills().isEmpty(), "No background fill for " + region);
        return region.getBackground().getFills().getLast().getFill();
    }

    private static void assertContrast(Paint text, Paint background) {
        assertInstanceOf(Color.class, text);
        assertInstanceOf(Color.class, background);
        double a = luminance((Color) text);
        double b = luminance((Color) background);
        double contrast = (Math.max(a, b) + 0.05) / (Math.min(a, b) + 0.05);
        assertTrue(contrast >= 4.5, "Insufficient contrast " + contrast + ": " + text + " on " + background);
    }

    private static double luminance(Color color) {
        return 0.2126 * linear(color.getRed()) + 0.7152 * linear(color.getGreen()) + 0.0722 * linear(color.getBlue());
    }

    private static double linear(double component) {
        return component <= 0.04045 ? component / 12.92 : Math.pow((component + 0.055) / 1.055, 2.4);
    }

    private static void runOnFxThread(Runnable action) throws Exception {
        CountDownLatch done = new CountDownLatch(1);
        AtomicReference<Throwable> failure = new AtomicReference<>();
        Platform.runLater(() -> {
            try {
                action.run();
            } catch (Throwable throwable) {
                failure.set(throwable);
            } finally {
                done.countDown();
            }
        });
        assertTrue(done.await(30, TimeUnit.SECONDS), "JavaFX dropdown test timed out.");
        if (failure.get() != null) {
            throw new AssertionError("JavaFX dropdown test failed.", failure.get());
        }
    }
}
