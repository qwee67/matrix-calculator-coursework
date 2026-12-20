import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Проверки арифметики и чтения файлов матриц. */
class MatrixTest {
    /** Создаёт матрицу из строковых значений без потери точности.
     * @param values строки элементов
     * @return созданная матрица */
    private static Matrix matrix(String[][] values) {
        BigDecimal[][] data = new BigDecimal[values.length][values[0].length];
        for (int i = 0; i < values.length; i++)
            for (int j = 0; j < values[0].length; j++) data[i][j] = new BigDecimal(values[i][j]);
        return new Matrix(data);
    }

    /** Проверяет результаты сложения, вычитания и произведения. */
    @Test
    void arithmetic() {
        Matrix a = matrix(new String[][] {{"1", "2"}, {"3", "4"}});
        Matrix b = matrix(new String[][] {{"5", "6"}, {"7", "8"}});
        assertEquals("6\t8\n10\t12", a.add(b).toString().replace("\r\n", "\n"));
        assertEquals("-4\t-4\n-4\t-4", a.subtract(b).toString().replace("\r\n", "\n"));
        assertEquals("19\t22\n43\t50", a.multiply(b).toString().replace("\r\n", "\n"));
        assertEquals("1", Matrix.format(a.get(0, 0)));
    }

    /** Проверяет прямоугольное произведение и несовместимые размеры. */
    @Test
    void rectangularMatrices() {
        Matrix a = matrix(new String[][] {{"1", "2", "3"}, {"4", "5", "6"}});
        Matrix b = matrix(new String[][] {{"7", "8"}, {"9", "10"}, {"11", "12"}});
        assertEquals("58\t64\n139\t154", a.multiply(b).toString().replace("\r\n", "\n"));
        assertThrows(IllegalArgumentException.class, () -> a.add(b));
        assertThrows(IllegalArgumentException.class, () -> a.determinant());
        assertThrows(IllegalArgumentException.class, () -> a.multiply(a));
    }

    /** Проверяет дробные, вырожденные и требующие перестановки случаи. */
    @Test
    void determinants() {
        assertEquals("0.3", Matrix.format(matrix(new String[][] {{"1.5", "2"}, {"3", "4.2"}}).determinant()));
        assertEquals("-2", Matrix.format(matrix(new String[][] {{"0", "1"}, {"2", "3"}}).determinant()));
        assertEquals("0", Matrix.format(matrix(new String[][] {{"1", "2"}, {"2", "4"}}).determinant()));
        assertEquals("0.001", Matrix.format(matrix(new String[][] {{"0.001"}}).determinant()));
        assertEquals(BigDecimal.ZERO, matrix(new String[][] {{"0.0", "1"}, {"0", "2"}}).determinant());
    }

    /** Проверяет чтение десятичных чисел и отказ при неверной ширине строки.
     * @param temp временный каталог
     * @throws IOException при ошибке подготовки файла */
    @Test
    void files(@TempDir Path temp) throws IOException {
        Path file = temp.resolve("matrix.txt");
        Files.writeString(file, "1,5 2\n3 4,2\n", StandardCharsets.UTF_8);
        assertEquals("0.3", Matrix.format(Matrix.read(file).determinant()));
        Files.writeString(file, "1 2\n3\n", StandardCharsets.UTF_8);
        assertThrows(IOException.class, () -> Matrix.read(file));
        Files.writeString(file, "1 2\n3 abc\n", StandardCharsets.UTF_8);
        assertThrows(IOException.class, () -> Matrix.read(file));
    }

    /** Сравнивает метод Барейса с независимой формулой определителя 3 × 3. */
    @Test
    void determinantsOfManySmallMatrices() {
        Random random = new Random(271828);
        for (int sample = 0; sample < 200; sample++) {
            int[][] a = new int[3][3];
            String[][] values = new String[3][3];
            for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) {
                a[i][j] = random.nextInt(11) - 5;
                values[i][j] = Integer.toString(a[i][j]);
            }
            int expected = a[0][0] * (a[1][1] * a[2][2] - a[1][2] * a[2][1])
                    - a[0][1] * (a[1][0] * a[2][2] - a[1][2] * a[2][0])
                    + a[0][2] * (a[1][0] * a[2][1] - a[1][1] * a[2][0]);
            assertEquals(Integer.toString(expected), Matrix.format(matrix(values).determinant()));
        }
    }

    /** Проверяет BOM, пустые строки и диагностику исходной строки.
     * @param temp временный каталог
     * @throws IOException при ошибке подготовки файла */
    @Test
    void fileParsingKeepsPhysicalLineNumbers(@TempDir Path temp) throws IOException {
        Path file = temp.resolve("matrix.txt");
        Files.writeString(file, "\uFEFF1,5 2\n\n3 4\n", StandardCharsets.UTF_8);
        assertEquals("1.5\t2\n3\t4", Matrix.read(file).toString().replace("\r\n", "\n"));
        Files.writeString(file, "\uFEFF1 2\n\n3 bad\n", StandardCharsets.UTF_8);
        IOException exception = assertThrows(IOException.class, () -> Matrix.read(file));
        assertEquals("Строка 3: неверное число «bad».", exception.getMessage());
    }
    /** Проверяет ограничение файла и диагностические сообщения.
     * @param temp временный каталог
     * @throws IOException при ошибке подготовки файла */
    @Test
    void rejectsOversizeAndMissingFiles(@TempDir Path temp) throws IOException {
        Path missing = temp.resolve("missing.txt");
        assertThrows(IOException.class, () -> Matrix.read(missing));
        assertThrows(IOException.class, () -> Matrix.read(temp));
        Path file = temp.resolve("large.txt");
        Files.writeString(file, " ".repeat((int) Matrix.MAX_FILE_BYTES + 1));
        assertThrows(IOException.class, () -> Matrix.read(file));
    }

    /** Проверяет Stream API форматирования и точность общего масштаба. */
    @Test
    void decimalFormattingAndScale() {
        Matrix m = matrix(new String[][] {{"1.500", "0.00"}, {"-2.125", "4.20"}});
        assertEquals("1.5\t0\n-2.125\t4.2", m.toString().replace("\r\n", "\n"));
        assertEquals("6.3", Matrix.format(m.determinant()));
    }

    /** Проверяет превышение размера матрицы и длины записи числа.
     * @param temp временный каталог
     * @throws IOException при ошибке подготовки файла */
    @Test
    void rejectsInvalidLimits(@TempDir Path temp) throws IOException {
        Path file = temp.resolve("limits.txt");
        for (String invalid : new String[] {"", "1 ".repeat(31), "1\n".repeat(31),
                "9".repeat(51), "1e3 2"}) {
            Files.writeString(file, invalid);
            assertThrows(IOException.class, () -> Matrix.read(file));
        }
    }

    /** Проверяет сохранение исходных данных после математической операции. */
    @Test
    void operationsDoNotMutateInputs() {
        Matrix a = matrix(new String[][] {{"1", "2"}, {"3", "4"}});
        Matrix b = matrix(new String[][] {{"5", "6"}, {"7", "8"}});
        String beforeA = a.toString();
        String beforeB = b.toString();
        a.add(b);
        a.subtract(b);
        a.multiply(b);
        a.determinant();
        assertEquals(beforeA, a.toString());
        assertEquals(beforeB, b.toString());
    }
}
