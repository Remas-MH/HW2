/**
 * Just a simple class that stores book info.
 * Nothing fancy, just title, author, isbn, and copies.
 */
public class Book {

    private final String title;
    private final String author;
    private final String isbn;
    private final int copies;

    /**
     * creates a book object with all required fields
     */
    public Book(String title, String author, String isbn, int copies) {
        this.title = title;
        this.author = author;
        this.isbn = isbn;
        this.copies = copies;
    }

    public String getTitle() { return title; }

    public String getAuthor() { return author; }

    public String getIsbn() { return isbn; }

    public int getCopies() { return copies; }

    /**
     * converts this book into the same format used in catalog.txt
     */
    public String toFileLine() {
        return title + ":" + author + ":" + isbn + ":" + copies;
    }
}