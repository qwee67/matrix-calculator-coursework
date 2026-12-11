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
    private final BigDecimal[][] elements;
    private final int rows;
    private final int columns;

    /** Создаёт матрицу и проверяет прямоугольность входного массива. */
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

    /** Возвращает число строк. */
    public int rows() { return rows; }
    /** Возвращает число столбцов. */
    public int columns() { return columns; }
    /** Возвращает элемент с индексами, начинающимися с нуля. */
    public BigDecimal get(int row, int column) { return elements[row][column]; }

    /** Каждая непустая строка файла содержит одну строку матрицы. */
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
            BigDecimal[] row = new BigDecimal[width];
            for (int j = 0; j < width; j++) {
                String value = parts[j].replace(',', '.');
                if (!value.matches("[+-]?\\d+(\\.\\d+)?") || value.length() > 50)
                    throw new IOException("Строка " + lineNumber + ": неверное число «" + parts[j] + "».");
                try { row[j] = new BigDecimal(value); }
                catch (NumberFormatException ex) { throw new IOException("Неверное число: " + parts[j], ex); }
            }
            data.add(row);
        }
        if (data.isEmpty()) throw new IOException("Файл не содержит матрицу.");
        return new Matrix(data.toArray(new BigDecimal[0][]));
    }

    /** Проверяет допустимость поэлементной операции с другой матрицей. */
    private void requireSameSize(Matrix other) {
        if (other == null || rows != other.rows || columns != other.columns)
            throw new IllegalArgumentException("Для сложения и вычитания размеры матриц должны совпадать.");
    }

    /** Возвращает сумму матриц одинакового размера. */
    public Matrix add(Matrix other) {
        requireSameSize(other);
        BigDecimal[][] result = new BigDecimal[rows][columns];
        for (int i = 0; i < rows; i++) for (int j = 0; j < columns; j++)
            result[i][j] = elements[i][j].add(other.elements[i][j]);
        return new Matrix(result);
    }

    /** Возвращает разность текущей и переданной матрицы. */
    public Matrix subtract(Matrix other) {
        requireSameSize(other);
        BigDecimal[][] result = new BigDecimal[rows][columns];
        for (int i = 0; i < rows; i++) for (int j = 0; j < columns; j++)
            result[i][j] = elements[i][j].subtract(other.elements[i][j]);
        return new Matrix(result);
    }

    /** Возвращает произведение текущей матрицы на переданную. */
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

    /** Точный определитель методом Барейса после масштабирования до целых. */
    public BigDecimal determinant() {
        if (rows != columns) throw new IllegalArgumentException("Определитель существует только для квадратной матрицы.");
        int scale = 0;
        for (BigDecimal[] row : elements) for (BigDecimal value : row)
            scale = Math.max(scale, value.scale());
        BigInteger[][] work = new BigInteger[rows][rows];
        for (int i = 0; i < rows; i++) for (int j = 0; j < rows; j++)
            work[i][j] = elements[i][j].movePointRight(scale).toBigIntegerExact();
        if (rows == 1) return new BigDecimal(work[0][0], scale);
        BigInteger previous = BigInteger.ONE;
        int sign = 1;
        for (int k = 0; k < rows - 1; k++) {
            int pivot = k;
            while (pivot < rows && work[pivot][k].signum() == 0) pivot++;
            if (pivot == rows) return BigDecimal.ZERO;
            if (pivot != k) {
                BigInteger[] temp = work[k]; work[k] = work[pivot]; work[pivot] = temp;
                sign = -sign;
            }
            BigInteger leading = work[k][k];
            for (int i = k + 1; i < rows; i++) {
                for (int j = k + 1; j < rows; j++) {
                    BigInteger numerator = work[i][j].multiply(leading).subtract(work[i][k].multiply(work[k][j]));
                    work[i][j] = numerator.divide(previous);
                }
                work[i][k] = BigInteger.ZERO;
            }
            previous = leading;
        }
        BigInteger value = work[rows - 1][rows - 1];
        if (sign < 0) value = value.negate();
        return new BigDecimal(value, scale * rows);
    }

    /** Форматирует число без экспоненты и незначащих конечных нулей. */
    public static String format(BigDecimal value) {
        if (value.signum() == 0) return "0";
        return value.stripTrailingZeros().toPlainString();
    }

    /** Возвращает строки матрицы с табуляцией между элементами. */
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
