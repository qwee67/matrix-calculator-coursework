import java.io.File;
import java.io.IOException;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** Графическое приложение для работы с двумя матрицами из файлов. */
public final class MatrixApplication extends Application {
    /** Журнал пользовательских действий. */
    private static final Logger LOG = LogManager.getLogger(MatrixApplication.class);
    /** Путь к первому файлу. */
    private final TextField pathA = new TextField();
    /** Путь ко второму файлу. */
    private final TextField pathB = new TextField();
    /** Просмотр первой матрицы. */
    private final TextArea viewA = textArea();
    /** Просмотр второй матрицы. */
    private final TextArea viewB = textArea();
    /** Область результата. */
    private final TextArea result = textArea();
    /** Состояние последней операции. */
    private final Label status = new Label("Выберите два файла и загрузите матрицы.");
    /** Первая загруженная матрица. */
    private Matrix matrixA;
    /** Вторая загруженная матрица. */
    private Matrix matrixB;
    /** Главное окно приложения. */
    private Stage stage;

    /** Создаёт окно, элементы управления и обработчики пользовательских действий.
     * @param primaryStage главное окно JavaFX */
    @Override
    public void start(Stage primaryStage) {
        stage = primaryStage;
        pathA.textProperty().addListener((observable, before, after) -> invalidateMatrices());
        pathB.textProperty().addListener((observable, before, after) -> invalidateMatrices());
        VBox root = new VBox(10, pathRow("Файл A:", pathA), pathRow("Файл B:", pathB),
                panels(), actions(), status);
        root.setPadding(new Insets(12));
        stage.setTitle("Матричный калькулятор");
        stage.setScene(new Scene(root, 1024, 650));
        stage.setMinWidth(820);
        stage.setMinHeight(560);
        stage.show();
        LOG.info("Приложение запущено");
    }

    /** Создаёт нередактируемое поле просмотра матрицы или результата.
     * @return подготовленное текстовое поле */
    private static TextArea textArea() {
        TextArea area = new TextArea();
        area.setEditable(false);
        area.setWrapText(false);
        area.setStyle("-fx-font-family: monospace; -fx-font-size: 15px;");
        VBox.setVgrow(area, Priority.ALWAYS);
        return area;
    }

    /** Создаёт строку ввода пути и кнопку выбора файла.
     * @param title подпись поля
     * @param input поле пути
     * @return строка элементов управления */
    private HBox pathRow(String title, TextField input) {
        Button browse = new Button("Обзор...");
        browse.setOnAction(event -> chooseFile(input));
        HBox.setHgrow(input, Priority.ALWAYS);
        return new HBox(8, new Label(title), input, browse);
    }

    /** Открывает файловый диалог и помещает выбранный путь в поле.
     * @param input поле, в которое записывается путь */
    private void chooseFile(TextField input) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Выберите файл матрицы");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Текстовые файлы", "*.txt"));
        try {
            File selected = chooser.showOpenDialog(stage);
            if (selected != null) {
                input.setText(selected.getAbsolutePath());
            }
        } catch (IllegalStateException | SecurityException exception) {
            LOG.warn("Ошибка диалога выбора файла", exception);
            showError("Не удалось открыть диалог выбора файла.");
        }
    }

    /** Размещает два исходных массива и область результата рядом.
     * @return панель просмотра */
    private HBox panels() {
        HBox row = new HBox(10, panel("Матрица A", viewA), panel("Матрица B", viewB),
                panel("Результат", result));
        VBox.setVgrow(row, Priority.ALWAYS);
        return row;
    }

    /** Создаёт подписанную область просмотра.
     * @param caption подпись области
     * @param area поле просмотра
     * @return контейнер с подписью и полем */
    private static VBox panel(String caption, TextArea area) {
        VBox box = new VBox(5, new Label(caption), area);
        HBox.setHgrow(box, Priority.ALWAYS);
        box.setMaxWidth(Double.MAX_VALUE);
        return box;
    }

    /** Создаёт кнопки загрузки и пяти математических операций.
     * @return сетка кнопок */
    private GridPane actions() {
        GridPane grid = new GridPane();
        grid.setHgap(8);
        grid.setVgap(8);
        grid.add(button("Загрузить матрицы", this::loadMatrices), 0, 0);
        grid.add(button("A + B", () -> calculate("A + B", (a, b) -> a.add(b).toString())), 1, 0);
        grid.add(button("A - B", () -> calculate("A - B", (a, b) -> a.subtract(b).toString())), 2, 0);
        grid.add(button("A × B", () -> calculate("A × B", (a, b) -> a.multiply(b).toString())), 0, 1);
        grid.add(button("Определитель A", () -> calculate("det(A)", (a, b) -> Matrix.format(a.determinant()))), 1, 1);
        grid.add(button("Определитель B", () -> calculate("det(B)", (a, b) -> Matrix.format(b.determinant()))), 2, 1);
        return grid;
    }

    /** Создаёт кнопку и связывает её нажатие с действием.
     * @param text подпись кнопки
     * @param action выполняемая команда
     * @return настроенная кнопка */
    private static Button button(String text, Runnable action) {
        Button button = new Button(text);
        button.setMaxWidth(Double.MAX_VALUE);
        button.setOnAction(event -> action.run());
        return button;
    }

    /** Сбрасывает ранее загруженные данные после изменения любого пути. */
    private void invalidateMatrices() {
        matrixA = null;
        matrixB = null;
        viewA.clear();
        viewB.clear();
        result.clear();
        status.setText("Пути изменены. Загрузите матрицы заново.");
    }

    /** Считывает оба файла и обновляет окно только после успешной загрузки пары. */
    private void loadMatrices() {
        try {
            validatePaths();
            Matrix first = readMatrix(pathA);
            Matrix second = readMatrix(pathB);
            displayLoadedMatrices(first, second);
        } catch (IOException | InvalidPathException | SecurityException exception) {
            handleLoadError(exception);
        }
    }

    /** Проверяет наличие обоих путей перед загрузкой.
     * @throws IOException если хотя бы один путь не указан */
    private void validatePaths() throws IOException {
        if (pathA.getText().trim().isEmpty() || pathB.getText().trim().isEmpty()) {
            throw new IOException("Укажите оба файла.");
        }
    }

    /** Считывает матрицу из файла, указанного в поле.
     * @param input поле пути
     * @return прочитанная матрица
     * @throws IOException при ошибке чтения */
    private static Matrix readMatrix(TextField input) throws IOException {
        return Matrix.read(Path.of(input.getText().trim()));
    }

    /** Обновляет окно только после успешной загрузки двух матриц.
     * @param first первая матрица
     * @param second вторая матрица */
    private void displayLoadedMatrices(Matrix first, Matrix second) {
        matrixA = first;
        matrixB = second;
        viewA.setText(first.toString());
        viewB.setText(second.toString());
        result.clear();
        status.setText("Матрицы загружены: A " + first.rows() + " × " + first.columns()
                + "; B " + second.rows() + " × " + second.columns() + ".");
        LOG.info("Матрицы загружены: A {}x{}, B {}x{}", first.rows(), first.columns(),
                second.rows(), second.columns());
    }

    /** Очищает устаревшие данные и показывает причину отказа.
     * @param exception возникшая ошибка */
    private void handleLoadError(Exception exception) {
        invalidateMatrices();
        LOG.warn("Ошибка загрузки матриц: {}", exception.getMessage());
        showError("Не удалось загрузить матрицы: " + exception.getMessage());
    }

    /** Представляет операцию над двумя загруженными матрицами. */
    @FunctionalInterface
    private interface Operation {
        /** Выполняет операцию и возвращает готовое к отображению значение.
         * @param first первая матрица
         * @param second вторая матрица
         * @return результат для отображения */
        String run(Matrix first, Matrix second);
    }

    /** Выполняет операцию и показывает результат либо объяснение ошибки.
     * @param caption название операции
     * @param operation вычисление для загруженных матриц */
    private void calculate(String caption, Operation operation) {
        if (matrixA == null || matrixB == null) {
            LOG.warn("Операция {} отклонена: матрицы не загружены", caption);
            showError("Сначала загрузите обе матрицы.");
            return;
        }
        try {
            String value = operation.run(matrixA, matrixB);
            result.setText(caption + ":\n\n" + value);
            status.setText("Выполнена операция " + caption + ".");
            LOG.info("Выполнена операция {}", caption);
        } catch (IllegalArgumentException | ArithmeticException exception) {
            result.clear();
            LOG.warn("Операция {} отклонена: {}", caption, exception.getMessage());
            showError(exception.getMessage());
        }
    }

    /** Показывает сообщение об ошибке в строке состояния и диалоге.
     * @param message описание ошибки */
    private void showError(String message) {
        status.setText(message);
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.initOwner(stage);
        alert.setTitle("Ошибка");
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    /** Фиксирует завершение работы приложения. */
    @Override
    public void stop() {
        LOG.info("Приложение завершено");
    }

    /** Запускает интерфейс JavaFX.
     * @param args аргументы командной строки */
    public static void main(String[] args) {
        launch(args);
    }
}
