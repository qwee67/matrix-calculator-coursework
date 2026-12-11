import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Проверки арифметики и чтения файлов матриц. */
class MatrixTest {
    /** Создаёт матрицу из строковых значений без потери точности. */
    private static Matrix matrix(String[][] values) {
        BigDecimal[][] data = new BigDecimal[values.length][values[0].length];
        for (int i = 0; i < values.length; i++)
            for (int j = 0; j < values[0].length; j++) data[i][j] = new BigDecimal(values[i][j]);
        return new Matrix(data);
    }

    /** Проверяет результаты сложения, вычитания и произведения. */
    @Test void arithmetic() {
        Matrix a = matrix(new String[][] {{"1", "2"}, {"3", "4"}});
        Matrix b = matrix(new String[][] {{"5", "6"}, {"7", "8"}});
        assertEquals("6\t8\n10\t12", a.add(b).toString().replace("\r\n", "\n"));
        assertEquals("-4\t-4\n-4\t-4", a.subtract(b).toString().replace("\r\n", "\n"));
        assertEquals("19\t22\n43\t50", a.multiply(b).toString().replace("\r\n", "\n"));
        assertEquals("1", Matrix.format(a.get(0, 0)));
    }

    /** Проверяет прямоугольное произведение и несовместимые размеры. */
    @Test void rectangularMatrices() {
        Matrix a = matrix(new String[][] {{"1", "2", "3"}, {"4", "5", "6"}});
        Matrix b = matrix(new String[][] {{"7", "8"}, {"9", "10"}, {"11", "12"}});
        assertEquals("58\t64\n139\t154", a.multiply(b).toString().replace("\r\n", "\n"));
        assertThrows(IllegalArgumentException.class, () -> a.add(b));
        assertThrows(IllegalArgumentException.class, () -> a.determinant());
        assertThrows(IllegalArgumentException.class, () -> a.multiply(a));
    }

    /** Проверяет дробные, вырожденные и требующие перестановки случаи. */
    @Test void determinants() {
        assertEquals("0.3", Matrix.format(matrix(new String[][] {{"1.5", "2"}, {"3", "4.2"}}).determinant()));
        assertEquals("-2", Matrix.format(matrix(new String[][] {{"0", "1"}, {"2", "3"}}).determinant()));
        assertEquals("0", Matrix.format(matrix(new String[][] {{"1", "2"}, {"2", "4"}}).determinant()));
        assertEquals("0.001", Matrix.format(matrix(new String[][] {{"0.001"}}).determinant()));
    }

    /** Проверяет чтение десятичных чисел и отказ при неверной ширине строки. */
    @Test void files(@TempDir Path temp) throws IOException {
        Path file = temp.resolve("matrix.txt");
        Files.writeString(file, "1,5 2\n3 4,2\n", StandardCharsets.UTF_8);
        assertEquals("0.3", Matrix.format(Matrix.read(file).determinant()));
        Files.writeString(file, "1 2\n3\n", StandardCharsets.UTF_8);
        assertThrows(IOException.class, () -> Matrix.read(file));
        Files.writeString(file, "1 2\n3 abc\n", StandardCharsets.UTF_8);
        assertThrows(IOException.class, () -> Matrix.read(file));
    }
}
