package org.pindb.ui;

import javafx.beans.binding.Bindings;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.util.Objects;
import java.util.function.IntFunction;

public final class PrintPreviewDialog {
    public enum Result {
        PRINT,
        BACK_TO_SETTINGS,
        CANCEL
    }

    private final Stage stage = new Stage();
    private final int pageCount;
    private final IntFunction<Image> renderPage;
    private final ImageView pageImage = new ImageView();
    private final StackPane pageHost = new StackPane();
    private final Label pageLabel = new Label();
    private final Button previous = new Button("Previous");
    private final Button next = new Button("Next");
    private Result result = Result.CANCEL;
    private int pageIndex;

    public PrintPreviewDialog(Window owner, String databaseName, int pageCount,
                              double pageWidth, double pageHeight, IntFunction<Image> renderPage) {
        this(owner, databaseName, pageCount, pageWidth, pageHeight, renderPage, "");
    }

    public PrintPreviewDialog(Window owner, String databaseName, int pageCount,
                              double pageWidth, double pageHeight, IntFunction<Image> renderPage,
                              String marginDetails) {
        this.pageCount = pageCount;
        this.renderPage = Objects.requireNonNull(renderPage, "renderPage");
        if (pageCount < 1) {
            throw new IllegalArgumentException("Print preview requires at least one page.");
        }

        stage.initOwner(owner);
        stage.initModality(Modality.WINDOW_MODAL);
        stage.setTitle("Print Preview — " + Objects.requireNonNullElse(databaseName, "PinDB"));
        stage.setMinWidth(720);
        stage.setMinHeight(560);

        Label description = new Label(
                "Review the exact pages PinDB will send to the selected printer. "
                        + "Use Back to Settings to make changes before printing."
                        + (marginDetails.isBlank() ? "" : "\n" + marginDetails));
        description.setWrapText(true);
        description.getStyleClass().add("subtitle-label");

        pageHost.setAlignment(Pos.TOP_CENTER);
        pageHost.setPadding(new Insets(18));
        pageHost.setStyle("-fx-background-color: #707780;");
        // Only the preview image belongs to this centered, padded container.
        // Printable nodes never enter the preview scene.
        pageImage.setFitWidth(pageWidth);
        pageImage.setFitHeight(pageHeight);
        pageImage.setSmooth(true);
        pageHost.getChildren().add(pageImage);

        ScrollPane scroll = new ScrollPane(pageHost);
        scroll.setFitToWidth(true);
        scroll.setFitToHeight(false);
        scroll.setPannable(true);

        previous.setOnAction(event -> showPage(pageIndex - 1));
        next.setOnAction(event -> showPage(pageIndex + 1));
        HBox navigation = new HBox(10, previous, pageLabel, next);
        navigation.setAlignment(Pos.CENTER);

        Button back = new Button("Back to Settings");
        Button cancel = new Button("Cancel");
        Button print = UiUtil.primaryButton("Print");
        back.setOnAction(event -> finish(Result.BACK_TO_SETTINGS));
        cancel.setOnAction(event -> finish(Result.CANCEL));
        print.setOnAction(event -> finish(Result.PRINT));

        HBox actions = new HBox(10, back, cancel, print);
        actions.setAlignment(Pos.CENTER_RIGHT);

        BorderPane footer = new BorderPane();
        footer.setCenter(navigation);
        footer.setRight(actions);

        VBox root = new VBox(12, description, scroll, footer);
        root.setPadding(new Insets(14));
        VBox.setVgrow(scroll, javafx.scene.layout.Priority.ALWAYS);

        Scene scene = new Scene(root, 920, 740);
        if (owner != null && owner.getScene() != null) {
            Bindings.bindContent(scene.getStylesheets(), owner.getScene().getStylesheets());
        }
        stage.setScene(scene);
        stage.setOnCloseRequest(event -> result = Result.CANCEL);
        stage.setOnHidden(event -> pageImage.setImage(null));

        showPage(0);
    }

    public Result showAndWait() {
        stage.showAndWait();
        return result;
    }

    private void showPage(int requestedIndex) {
        int index = Math.max(0, Math.min(requestedIndex, pageCount - 1));
        Image image = Objects.requireNonNull(renderPage.apply(index), "preview image");
        pageImage.setImage(image);
        pageIndex = index;
        pageLabel.setText("Page " + (pageIndex + 1) + " of " + pageCount);
        previous.setDisable(pageIndex == 0);
        next.setDisable(pageIndex >= pageCount - 1);
    }

    private void finish(Result nextResult) {
        result = nextResult;
        pageImage.setImage(null);
        stage.close();
    }
}
