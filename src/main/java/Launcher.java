/** Запускает JavaFX-приложение из исполняемого JAR и из Gradle. */
public final class Launcher {
    /** Запрет создания экземпляра служебного класса. */
    private Launcher() { }

    /** Передаёт аргументы в точку входа графического приложения.
     * @param args аргументы командной строки */
    public static void main(String[] args) {
        MatrixApplication.main(args);
    }
}
