import java.io.IOException;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Прямоугольная матрица десятичных чисел с точными операциями. */
public final class Matrix {
    /** Максимальное число строк или столбцов в одном файле. */
    public static final int MAX_DIMENSION = 30;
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
        if (source == null || source.length == 0 || source.length > MAX_DIMENSION
                || source[0] == null || source[0].length == 0
                || source[0].length > MAX_DIMENSION) {
            throw new IllegalArgumentException("Размер матрицы должен быть от 1 до 30.");
        }
        rows = source.length;
        columns = source[0].length;
        elements = new BigDecimal[rows][columns];
        for (int i = 0; i < rows; i++) {
            if (source[i] == null || source[i].length != columns) {
                throw new IllegalArgumentException("Строки матрицы имеют разную длину.");
            }
            for (int j = 0; j < columns; j++) {
                if (source[i][j] == null) throw new IllegalArgumentException("Отсутствует элемент.");
                elements[i][j] = source[i][j];
            }
        }
    }

    /** Возвращает число строк.
     * @return число строк */
    public int rows() { return rows; }
    /** Возвращает число столбцов.
     * @return число столбцов */
    public int columns() { return columns; }
    /** Возвращает элемент с индексами, начинающимися с нуля.
     * @param row номер строки
     * @param column номер столбца
     * @return элемент матрицы */
    public BigDecimal get(int row, int column) { return elements[row][column]; }

    /** Каждая непустая строка файла содержит одну строку матрицы.
     * @param path путь к UTF-8 файлу
     * @return прочитанная матрица
     * @throws IOException при ошибке чтения или неверном формате */
    public static Matrix read(Path path) throws IOException {
        List<String> lines = Files.readAllLines(path, StandardCharsets.UTF_8);
        List<BigDecimal[]> data = new ArrayList<>();
        int width = -1;
        int lineNumber = 0;
        for (String line : lines) {
            lineNumber++;
            if (lineNumber == 1 && line.startsWith("\uFEFF")) line = line.substring(1);
            line = line.trim();
            if (line.isEmpty()) continue;
            String[] parts = line.split("\\s+");
            if (width < 0) width = parts.length;
            if (parts.length != width) throw new IOException("Строка " + lineNumber + ": неверное число элементов.");
            if (width > MAX_DIMENSION || data.size() >= MAX_DIMENSION)
                throw new IOException("Размер матрицы не должен превышать 30 × 30.");
            data.add(parseRow(parts, lineNumber));
        }
        if (data.isEmpty()) throw new IOException("Файл не содержит матрицу.");
        return new Matrix(data.toArray(new BigDecimal[0][]));
    }

    /** Разбирает элементы одной строки, сохраняя номер строки в сообщении об ошибке.
     * @param parts строковые представления чисел
     * @param lineNumber номер строки исходного файла
     * @return элементы строки
     * @throws IOException при неверном числе */
    private static BigDecimal[] parseRow(String[] parts, int lineNumber) throws IOException {
        BigDecimal[] row = new BigDecimal[parts.length];
        for (int j = 0; j < parts.length; j++) {
            String value = parts[j].replace(',', '.');
            if (!value.matches("[+-]?\\d+(\\.\\d+)?") || value.length() > 50)
                throw new IOException("Строка " + lineNumber + ": неверное число «" + parts[j] + "».");
            try { row[j] = new BigDecimal(value); }
            catch (NumberFormatException ex) { throw new IOException("Неверное число: " + parts[j], ex); }
        }
        return row;
    }

    /** Проверяет допустимость поэлементной операции с другой матрицей.
     * @param other вторая матрица
     * @throws IllegalArgumentException если размеры отличаются */
    private void requireSameSize(Matrix other) {
        if (other == null || rows != other.rows || columns != other.columns)
            throw new IllegalArgumentException("Для сложения и вычитания размеры матриц должны совпадать.");
    }

    /** Возвращает сумму матриц одинакового размера.
     * @param other второе слагаемое
     * @return матрица суммы */
    public Matrix add(Matrix other) {
        requireSameSize(other);
        BigDecimal[][] result = new BigDecimal[rows][columns];
        for (int i = 0; i < rows; i++) for (int j = 0; j < columns; j++)
            result[i][j] = elements[i][j].add(other.elements[i][j]);
        return new Matrix(result);
    }

    /** Возвращает разность текущей и переданной матрицы.
     * @param other вычитаемая матрица
     * @return матрица разности */
    public Matrix subtract(Matrix other) {
        requireSameSize(other);
        BigDecimal[][] result = new BigDecimal[rows][columns];
        for (int i = 0; i < rows; i++) for (int j = 0; j < columns; j++)
            result[i][j] = elements[i][j].subtract(other.elements[i][j]);
        return new Matrix(result);
    }

    /** Возвращает произведение текущей матрицы на переданную.
     * @param other правый множитель
     * @return матрица произведения
     * @throws IllegalArgumentException если размеры несовместимы */
    public Matrix multiply(Matrix other) {
        if (other == null || columns != other.rows)
            throw new IllegalArgumentException("Для A × B число столбцов A должно равняться числу строк B.");
        BigDecimal[][] result = new BigDecimal[rows][other.columns];
        for (int i = 0; i < rows; i++) {
            for (int j = 0; j < other.columns; j++) {
                BigDecimal sum = BigDecimal.ZERO;
                for (int k = 0; k < columns; k++)
                    sum = sum.add(elements[i][k].multiply(other.elements[k][j]));
                result[i][j] = sum;
            }
        }
        return new Matrix(result);
    }

    /** Точный определитель методом Барейса после масштабирования до целых.
     * @return определитель квадратной матрицы
     * @throws IllegalArgumentException если матрица не квадратная */
    public BigDecimal determinant() {
        if (rows != columns) throw new IllegalArgumentException("Определитель существует только для квадратной матрицы.");
        int scale = maxScale();
        BigInteger[][] work = scaledElements(scale);
        if (rows == 1) return new BigDecimal(work[0][0], scale);
        BigInteger value = bareiss(work);
        if (value == null) return BigDecimal.ZERO;
        return new BigDecimal(value, scale * rows);
    }

    /** Определяет общий масштаб для точного перехода к целым числам.
     * @return максимальное число знаков после запятой */
    private int maxScale() {
        int scale = 0;
        for (BigDecimal[] row : elements) for (BigDecimal value : row)
            scale = Math.max(scale, value.scale());
        return scale;
    }

    /** Создаёт целочисленную копию матрицы с заданным масштабом.
     * @param scale общий десятичный масштаб
     * @return массив масштабированных элементов */
    private BigInteger[][] scaledElements(int scale) {
        BigInteger[][] work = new BigInteger[rows][rows];
        for (int i = 0; i < rows; i++) for (int j = 0; j < rows; j++)
            work[i][j] = elements[i][j].movePointRight(scale).toBigIntegerExact();
        return work;
    }

    /** Вычисляет определитель целочисленной копии.
     * @param work квадратный массив, изменяемый при вычислении
     * @return определитель или null при отсутствии ведущего элемента */
    private static BigInteger bareiss(BigInteger[][] work) {
        int size = work.length;
        BigInteger previous = BigInteger.ONE;
        int sign = 1;
        for (int k = 0; k < size - 1; k++) {
            int pivot = k;
            while (pivot < size && work[pivot][k].signum() == 0) pivot++;
            if (pivot == size) return null;
            if (pivot != k) {
                BigInteger[] temp = work[k]; work[k] = work[pivot]; work[pivot] = temp;
                sign = -sign;
            }
            BigInteger leading = work[k][k];
            for (int i = k + 1; i < size; i++) {
                for (int j = k + 1; j < size; j++) {
                    BigInteger numerator = work[i][j].multiply(leading).subtract(work[i][k].multiply(work[k][j]));
                    work[i][j] = numerator.divide(previous);
                }
                work[i][k] = BigInteger.ZERO;
            }
            previous = leading;
        }
        BigInteger value = work[size - 1][size - 1];
        if (sign < 0) value = value.negate();
        return value;
    }

    /** Форматирует число без экспоненты и незначащих конечных нулей.
     * @param value исходное число
     * @return десятичное представление */
    public static String format(BigDecimal value) {
        if (value.signum() == 0) return "0";
        return value.stripTrailingZeros().toPlainString();
    }

    /** Возвращает строки матрицы с табуляцией между элементами.
     * @return текстовое представление матрицы */
    @Override public String toString() {
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < rows; i++) {
            if (i > 0) text.append(System.lineSeparator());
            for (int j = 0; j < columns; j++) {
                if (j > 0) text.append('\t');
                text.append(format(elements[i][j]));
            }
        }
        return text.toString();
    }
}
