package ru.bmstu.documentviewer;

import java.io.IOException;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;

public final class App extends Application {
    @Override
    public void start(Stage stage) throws IOException {
        var loader = new FXMLLoader(App.class.getResource("Scene.fxml"));
        stage.setTitle("DocumentViewer — ЛР4");
        stage.setScene(new Scene(loader.load(), 850, 580));
        stage.setMinWidth(480);
        stage.setMinHeight(320);
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}

