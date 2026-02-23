import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/**
 * A simple library book tracker program.
 *
 * This program reads a text file that contains books
 * in this format:
 *
 * title:author:isbn:copies
 *
 *  the program will:
 * - search by title keyword
 * - search by 13-digit ISBN
 * - add a new book record
 *
 * If something goes wrong, the error is written
 * into errors.log in the same directory.
 *
 * At the end of each run, the program prints
 * simple statistics about what happened.
 */
public class LibraryBookTracker {

    /**
     * Number of valid records successfully processed
     * from the catalog file.
     */
    private static int validRecords = 0;

    /**
     * Number of search results found
     * during this run.
     */
    private static int searchResults = 0;

    /**
     * Number of books added
     * during this run.
     */
    private static int booksAdded = 0;

    /**
     * Total number of errors encountered.
     */
    private static int errorsCount = 0;

    /**
     * Main method.
     *
     * args[0] -> path to the catalog file (.txt)
     * args[1] -> operation (keyword, ISBN, or new record)
     */
    public static void main(String[] args) {

        Path catalogPath = null;

        try {

            if (args == null || args.length < 2) {
                throw new InsufficientArgumentsException("At least 2 arguments are required.");
            }

            catalogPath = Paths.get(args[0]);

            if (!args[0].toLowerCase().endsWith(".txt")) {
                throw new InvalidFileNameException("Catalog file must end with .txt");
            }

            if (!Files.exists(catalogPath)) {
                Files.createFile(catalogPath);
            }

            String operation = args[1].trim();

            // Add new book (title:author:isbn:copies)
            if (operation.split(":").length == 4) {

                Book newBook = parseLine(operation);
                addBook(catalogPath, newBook);
                booksAdded++;
                printSingle(newBook);
            }

            // Search by ISBN
            else if (operation.length() == 13) {

                if (!isDigits(operation)) {
                    throw new InvalidISBNException("ISBN must contain only digits.");
                }

                Book result = searchByISBN(catalogPath, operation);

                if (result != null) {
                    searchResults = 1;
                }

                printSingle(result);
            }

            // Search by the title 
            else {

                List<Book> results = searchByTitle(catalogPath, operation);
                searchResults = results.size();
                printList(results);
            }

        } catch (BookCatalogException e) {

            errorsCount++;

            System.out.println(e.getClass().getSimpleName() + ": " + e.getMessage());

            logError(catalogPath,
                    e.getClass().getSimpleName(),
                    e.getMessage(),
                    (args != null && args.length > 1) ? args[1] : "invalid input");

        } catch (Exception e) {
            errorsCount++;
            System.out.println("UnexpectedError: " + e.getMessage());
        }

        printStatistics();
    }

    /**
     * Checks if a string contains only digits.
     */
    private static boolean isDigits(String s) {
        for (char c : s.toCharArray()) {
            if (!Character.isDigit(c)) return false;
        }
        return true;
    }

    /**
     * Parses a line into a Book object.
     * Validates all fields before creating the object.
     * Throws a custom exception if something is wrong.
     */
    private static Book parseLine(String line) throws BookCatalogException {

        String[] parts = line.split(":");

        if (parts.length != 4) {
            throw new MalformedBookEntryException("Invalid record format.");
        }

        String title = parts[0].trim();
        String author = parts[1].trim();
        String isbn = parts[2].trim();
        String copiesStr = parts[3].trim();

        if (title.isEmpty() || author.isEmpty()) {
            throw new MalformedBookEntryException("Title or author cannot be empty.");
        }

        if (isbn.length() != 13 || !isDigits(isbn)) {
            throw new InvalidISBNException("ISBN must be exactly 13 digits.");
        }

        int copies;
        try {
            copies = Integer.parseInt(copiesStr);
        } catch (Exception e) {
            throw new MalformedBookEntryException("Copies must be a positive number.");
        }

        if (copies <= 0) {
            throw new MalformedBookEntryException("Copies must be greater than zero.");
        }

        return new Book(title, author, isbn, copies);
    }

    /**
     * Loads all valid books from the catalog file.
     * Invalid lines are logged and skipped.
     */
    private static List<Book> loadBooks(Path path) throws Exception {

        List<Book> books = new ArrayList<>();
        List<String> lines = Files.readAllLines(path, StandardCharsets.UTF_8);

        for (String line : lines) {

            if (line.trim().isEmpty()) continue;

            try {
                books.add(parseLine(line.trim()));
                validRecords++;
            } catch (BookCatalogException e) {
                errorsCount++;
                logError(path,
                        e.getClass().getSimpleName(),
                        e.getMessage(),
                        line);
            }
        }

        return books;
    }

    /**
     * Adds a new book to the catalog,
     * then keeps the file sorted by title.
     */
    private static void addBook(Path path, Book newBook) throws Exception {

        List<Book> books = loadBooks(path);
        books.add(newBook);

        books.sort(Comparator.comparing(Book::getTitle, String.CASE_INSENSITIVE_ORDER));

        List<String> output = new ArrayList<>();
        for (Book b : books) {
            output.add(b.toFileLine());
        }

        Files.write(path, output, StandardCharsets.UTF_8, StandardOpenOption.TRUNCATE_EXISTING);
    }

    /**
     * Searches for a book using an exact ISBN match.
     * Throws an exception if duplicate ISBNs are found.
     */
    private static Book searchByISBN(Path path, String isbn) throws Exception {

        List<Book> books = loadBooks(path);

        Book found = null;
        int count = 0;

        for (Book b : books) {
            if (b.getIsbn().equals(isbn)) {
                found = b;
                count++;
            }
        }

        if (count > 1) {
            throw new DuplicateISBNException("Duplicate ISBN found.");
        }

        return found;
    }

    /**
     * Searches for books where the title contains
     * the given keyword (case-insensitive).
     */
    private static List<Book> searchByTitle(Path path, String keyword) throws Exception {

        List<Book> books = loadBooks(path);
        List<Book> results = new ArrayList<>();

        for (Book b : books) {
            if (b.getTitle().toLowerCase().contains(keyword.toLowerCase())) {
                results.add(b);
            }
        }

        results.sort(Comparator.comparing(Book::getTitle, String.CASE_INSENSITIVE_ORDER));
        return results;
    }

    /**
     * Prints one book in aligned columns.
     */
    private static void printSingle(Book b) {

        printHeader();

        if (b == null) {
            System.out.println("(no results)");
            return;
        }

        System.out.printf("%-30s %-20s %-13s %d%n",
                b.getTitle(), b.getAuthor(), b.getIsbn(), b.getCopies());
    }

    /**
     * Prints multiple books in aligned columns.
     */
    private static void printList(List<Book> books) {

        printHeader();

        if (books.isEmpty()) {
            System.out.println("(no results)");
            return;
        }

        for (Book b : books) {
            System.out.printf("%-30s %-20s %-13s %d%n",
                    b.getTitle(), b.getAuthor(), b.getIsbn(), b.getCopies());
        }
    }

    /**
     * Prints the table header.
     */
    private static void printHeader() {
        System.out.printf("%-30s %-20s %-13s %s%n", "Title", "Author", "ISBN", "Copies");
        System.out.println("--------------------------------------------------------------");
    }

    /**
     * Writes one error line into errors.log.
     */
    private static void logError(Path path, String type, String message, String input) {
        try {
            Path logPath = (path != null && path.getParent() != null)
                    ? path.getParent().resolve("errors.log")
                    : Paths.get("errors.log");

            String logLine = type + " | " + message + " | " + input + System.lineSeparator();

            Files.writeString(logPath,
                    logLine,
                    StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.APPEND);

        } catch (Exception ignored) {}
    }

    /**
     * Prints statistics at the end of the program.
     */
    private static void printStatistics() {

        System.out.println();
        System.out.println("Statistics:");
        System.out.println("Valid records processed: " + validRecords);
        System.out.println("Search results: " + searchResults);
        System.out.println("Books added: " + booksAdded);
        System.out.println("Errors encountered: " + errorsCount);
        System.out.println("Thank you for using the Library Book Tracker.");
    }
}