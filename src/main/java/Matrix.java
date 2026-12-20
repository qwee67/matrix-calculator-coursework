import java.io.BufferedReader;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.BinaryOperator;
import java.util.stream.Collectors;

/** Прямоугольная матрица десятичных чисел с точными операциями. */
public final class Matrix {
    /** Максимальное число строк или столбцов в одном файле. */
    public static final int MAX_DIMENSION = 30;
    /** Максимальный размер исходного файла в байтах. */
    public static final long MAX_FILE_BYTES = 1_048_576;
    /** Элементы матрицы. */
    private final BigDecimal[][] elements;
    /** Число строк. */
    private final int rows;
    /** Число столбцов. */
    private final int columns;

    /** Создаёт матрицу и проверяет прямоугольность входного массива.
     * @param source прямоугольный массив элементов
     * @throws IllegalArgumentException если размеры или элементы недопустимы
     */
    public Matrix(BigDecimal[][] source) {
        validateDimensions(source);
        rows = source.length;
        columns = source[0].length;
        elements = new BigDecimal[rows][columns];
        for (int i = 0; i < rows; i++) {
            copyRow(source[i], elements[i]);
        }
    }

    /** Проверяет размеры исходного массива.
     * @param source массив, из которого создаётся матрица */
    private static void validateDimensions(BigDecimal[][] source) {
        if (source == null || source.length == 0 || source.length > MAX_DIMENSION
                || source[0] == null || source[0].length == 0
                || source[0].length > MAX_DIMENSION) {
            throw new IllegalArgumentException("Размер матрицы должен быть от 1 до 30.");
        }
    }

    /** Проверяет строку и копирует её элементы.
     * @param source строка исходного массива
     * @param target строка новой матрицы */
    private static void copyRow(BigDecimal[] source, BigDecimal[] target) {
        if (source == null || source.length != target.length) {
            throw new IllegalArgumentException("Строки матрицы имеют разную длину.");
        }
        for (int j = 0; j < target.length; j++) {
            if (source[j] == null) {
                throw new IllegalArgumentException("Отсутствует элемент.");
            }
            target[j] = source[j];
        }
    }

    /** Возвращает число строк.
     * @return число строк */
    public int rows() {
        return rows;
    }
    /** Возвращает число столбцов.
     * @return число столбцов */
    public int columns() {
        return columns;
    }
    /** Возвращает элемент с индексами, начинающимися с нуля.
     * @param row номер строки
     * @param column номер столбца
     * @return элемент матрицы */
    public BigDecimal get(int row, int column) {
        return elements[row][column];
    }

    /** Каждая непустая строка файла содержит одну строку матрицы.
     * @param path путь к UTF-8 файлу
     * @return прочитанная матрица
     * @throws IOException при ошибке чтения или неверном формате */
    public static Matrix read(Path path) throws IOException {
        validateFile(path);
        List<BigDecimal[]> data = new ArrayList<>();
        try (BufferedReader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            String line;
            int lineNumber = 0;
            while ((line = reader.readLine()) != null) {
                lineNumber++;
                appendRow(data, normalizeLine(line, lineNumber), lineNumber);
            }
        }
        if (data.isEmpty()) {
            throw new IOException("Файл не содержит матрицу.");
        }
        return new Matrix(data.toArray(new BigDecimal[0][]));
    }

    /** Проверяет, что путь ведёт к обычному файлу допустимого размера.
     * @param path путь исходного файла
     * @throws IOException если файл отсутствует или слишком велик */
    private static void validateFile(Path path) throws IOException {
        if (!Files.isRegularFile(path)) {
            throw new IOException("Не найден обычный файл: " + path);
        }
        if (Files.size(path) > MAX_FILE_BYTES) {
            throw new IOException("Размер файла не должен превышать 1 МиБ.");
        }
    }

    /** Удаляет BOM в начале файла и крайние пробельные символы.
     * @param line исходная строка
     * @param lineNumber физический номер строки
     * @return нормализованная строка */
    private static String normalizeLine(String line, int lineNumber) {
        if (lineNumber == 1 && line.startsWith("\uFEFF")) {
            line = line.substring(1);
        }
        return line.trim();
    }

    /** Добавляет непустую строку после проверки её ширины и размеров матрицы.
     * @param data прочитанные строки
     * @param line нормализованная строка файла
     * @param lineNumber номер строки исходного файла
     * @throws IOException если строка некорректна */
    private static void appendRow(List<BigDecimal[]> data, String line, int lineNumber)
            throws IOException {
        if (line.isEmpty()) {
            return;
        }
        String[] parts = line.split("\\s+");
        if (!data.isEmpty() && parts.length != data.get(0).length) {
            throw new IOException("Строка " + lineNumber + ": неверное число элементов.");
        }
        if (parts.length > MAX_DIMENSION || data.size() >= MAX_DIMENSION) {
            throw new IOException("Размер матрицы не должен превышать 30 × 30.");
        }
        data.add(parseRow(parts, lineNumber));
    }

    /** Разбирает элементы одной строки, сохраняя номер строки в сообщении об ошибке.
     * @param parts строковые представления чисел
     * @param lineNumber номер строки исходного файла
     * @return элементы строки
     * @throws IOException при неверном числе */
    private static BigDecimal[] parseRow(String[] parts, int lineNumber) throws IOException {
        BigDecimal[] row = new BigDecimal[parts.length];
        for (int j = 0; j < parts.length; j++) {
            row[j] = parseNumber(parts[j], lineNumber);
        }
        return row;
    }

    /** Проверяет и преобразует отдельный элемент матрицы.
     * @param token исходная запись элемента
     * @param lineNumber номер строки файла
     * @return десятичное значение
     * @throws IOException при неверной записи */
    private static BigDecimal parseNumber(String token, int lineNumber) throws IOException {
        String value = token.replace(',', '.');
        if (value.length() > 50 || !value.matches("[+-]?\\d+(\\.\\d+)?")) {
            throw new IOException("Строка " + lineNumber + ": неверное число «" + token + "».");
        }
        try {
            return new BigDecimal(value);
        } catch (NumberFormatException exception) {
            throw new IOException("Строка " + lineNumber + ": неверное число «" + token + "».", exception);
        }
    }

    /** Проверяет допустимость поэлементной операции с другой матрицей.
     * @param other вторая матрица
     * @throws IllegalArgumentException если размеры отличаются */
    private void requireSameSize(Matrix other) {
        if (other == null || rows != other.rows || columns != other.columns) {
            throw new IllegalArgumentException("Для сложения и вычитания размеры матриц должны совпадать.");
        }
    }

    /** Возвращает сумму матриц одинакового размера.
     * @param other второе слагаемое
     * @return матрица суммы */
    public Matrix add(Matrix other) {
        return combine(other, BigDecimal::add);
    }

    /** Возвращает разность текущей и переданной матрицы.
     * @param other вычитаемая матрица
     * @return матрица разности */
    public Matrix subtract(Matrix other) {
        return combine(other, BigDecimal::subtract);
    }

    /** Выполняет общую поэлементную операцию над матрицами одинакового размера.
     * @param other вторая матрица
     * @param operation операция над парой элементов
     * @return новая матрица */
    private Matrix combine(Matrix other, BinaryOperator<BigDecimal> operation) {
        requireSameSize(other);
        BigDecimal[][] result = new BigDecimal[rows][columns];
        for (int i = 0; i < rows; i++) {
            for (int j = 0; j < columns; j++) {
                result[i][j] = operation.apply(elements[i][j], other.elements[i][j]);
            }
        }
        return new Matrix(result);
    }

    /** Возвращает произведение текущей матрицы на переданную.
     * @param other правый множитель
     * @return матрица произведения
     * @throws IllegalArgumentException если размеры несовместимы */
    public Matrix multiply(Matrix other) {
        if (other == null || columns != other.rows) {
            throw new IllegalArgumentException("Для A × B число столбцов A должно равняться числу строк B.");
        }
        BigDecimal[][] result = new BigDecimal[rows][other.columns];
        for (int i = 0; i < rows; i++) {
            for (int j = 0; j < other.columns; j++) {
                result[i][j] = dotProduct(other, i, j);
            }
        }
        return new Matrix(result);
    }

    /** Вычисляет скалярное произведение строки и столбца.
     * @param other правый множитель
     * @param row индекс строки первой матрицы
     * @param column индекс столбца второй матрицы
     * @return элемент произведения */
    private BigDecimal dotProduct(Matrix other, int row, int column) {
        BigDecimal sum = BigDecimal.ZERO;
        for (int k = 0; k < columns; k++) {
            sum = sum.add(elements[row][k].multiply(other.elements[k][column]));
        }
        return sum;
    }

    /** Точный определитель методом Барейса после масштабирования до целых.
     * @return определитель квадратной матрицы
     * @throws IllegalArgumentException если матрица не квадратная */
    public BigDecimal determinant() {
        if (rows != columns) {
            throw new IllegalArgumentException("Определитель существует только для квадратной матрицы.");
        }
        int scale = maxScale();
        BigInteger[][] work = scaledElements(scale);
        if (rows == 1) {
            return new BigDecimal(work[0][0], scale);
        }
        BigInteger value = bareiss(work);
        if (value.signum() == 0) {
            return BigDecimal.ZERO;
        }
        return new BigDecimal(value, scale * rows);
    }

    /** Определяет общий масштаб для точного перехода к целым числам.
     * @return максимальное число знаков после запятой */
    private int maxScale() {
        return Arrays.stream(elements)
                .flatMap(Arrays::stream)
                .mapToInt(value -> Math.max(0, value.scale()))
                .max()
                .orElse(0);
    }

    /** Создаёт целочисленную копию матрицы с заданным масштабом.
     * @param scale общий десятичный масштаб
     * @return массив масштабированных элементов */
    private BigInteger[][] scaledElements(int scale) {
        BigInteger[][] work = new BigInteger[rows][rows];
        for (int i = 0; i < rows; i++) {
            for (int j = 0; j < rows; j++) {
                work[i][j] = elements[i][j].movePointRight(scale).toBigIntegerExact();
            }
        }
        return work;
    }

    /** Вычисляет определитель целочисленной копии.
     * @param work квадратный массив, изменяемый при вычислении
     * @return целочисленный определитель */
    private static BigInteger bareiss(BigInteger[][] work) {
        BigInteger previous = BigInteger.ONE;
        int sign = 1;
        for (int k = 0; k < work.length - 1; k++) {
            int pivot = findPivot(work, k);
            if (pivot == work.length) {
                return BigInteger.ZERO;
            }
            if (pivot != k) {
                swapRows(work, k, pivot);
                sign = -sign;
            }
            BigInteger leading = work[k][k];
            eliminateColumn(work, k, previous, leading);
            previous = leading;
        }
        BigInteger value = work[work.length - 1][work.length - 1];
        return sign < 0 ? value.negate() : value;
    }

    /** Ищет ненулевой ведущий элемент в текущем столбце.
     * @param work рабочий массив
     * @param column номер столбца
     * @return индекс найденной строки или длина массива */
    private static int findPivot(BigInteger[][] work, int column) {
        int row = column;
        while (row < work.length && work[row][column].signum() == 0) {
            row++;
        }
        return row;
    }

    /** Меняет местами две строки рабочей матрицы.
     * @param work рабочий массив
     * @param first индекс первой строки
     * @param second индекс второй строки */
    private static void swapRows(BigInteger[][] work, int first, int second) {
        BigInteger[] temp = work[first];
        work[first] = work[second];
        work[second] = temp;
    }

    /** Выполняет один шаг исключения по методу Барейса.
     * @param work рабочий массив
     * @param k индекс ведущей позиции
     * @param previous предыдущий ведущий элемент
     * @param leading текущий ведущий элемент */
    private static void eliminateColumn(BigInteger[][] work, int k,
                                        BigInteger previous, BigInteger leading) {
        for (int i = k + 1; i < work.length; i++) {
            for (int j = k + 1; j < work.length; j++) {
                BigInteger numerator = work[i][j].multiply(leading)
                        .subtract(work[i][k].multiply(work[k][j]));
                work[i][j] = numerator.divide(previous);
            }
            work[i][k] = BigInteger.ZERO;
        }
    }

    /** Форматирует число без экспоненты и незначащих конечных нулей.
     * @param value исходное число
     * @return десятичное представление */
    public static String format(BigDecimal value) {
        if (value.signum() == 0) {
            return "0";
        }
        return value.stripTrailingZeros().toPlainString();
    }

    /** Возвращает строки матрицы с табуляцией между элементами.
     * @return текстовое представление матрицы */
    @Override
    public String toString() {
        return Arrays.stream(elements)
                .map(Matrix::formatRow)
                .collect(Collectors.joining(System.lineSeparator()));
    }

    /** Преобразует строку матрицы в текст с разделением табуляцией.
     * @param row элементы строки
     * @return текстовое представление строки */
    private static String formatRow(BigDecimal[] row) {
        return Arrays.stream(row)
                .map(Matrix::format)
                .collect(Collectors.joining("\t"));
    }
}
