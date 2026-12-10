package ru.bmstu.documentviewer;

import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.MenuItem;
import javafx.scene.web.HTMLEditor;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

public final class PrimaryController {
    @FXML private HTMLEditor editor;
    @FXML private MenuItem openItem;

    @FXML
    private void openDocument() {
        var chooser = new FileChooser();
        chooser.setTitle("Открыть документ");
        chooser.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter("Документы", "*.docx", "*.doc", "*.pdf",
                        "*.txt", "*.rtf", "*.odt", "*.html", "*.htm"),
                new FileChooser.ExtensionFilter("Все файлы", "*.*"));
        var stage = (Stage) editor.getScene().getWindow();
        var file = chooser.showOpenDialog(stage);
        if (file == null) {
            return;
        }

        // Разбор документа может занять время, поэтому выполняем его вне потока JavaFX.
        var load = new Task<String>() {
            @Override
            protected String call() throws Exception {
                return new DocumentProperty(file.getAbsolutePath()).getHTML();
            }
        };
        openItem.setDisable(true);
        load.setOnSucceeded(event -> {
            editor.setHtmlText(load.getValue());
            stage.setTitle(file.getName() + " — DocumentViewer");
            openItem.setDisable(false);
        });
        load.setOnFailed(event -> {
            openItem.setDisable(false);
            var alert = new Alert(Alert.AlertType.ERROR);
            alert.initOwner(stage);
            alert.setTitle("Ошибка открытия документа");
            alert.setHeaderText("Не удалось открыть «" + file.getName() + "»");
            alert.setContentText(load.getException().getMessage());
            alert.showAndWait();
        });
        var worker = new Thread(load, "document-loader");
        worker.setDaemon(true);
        worker.start();
    }
}

