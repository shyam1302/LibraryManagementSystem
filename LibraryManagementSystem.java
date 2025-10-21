import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.util.*;

class Book {
    private String id;
    private String title;
    private String author;
    private boolean issued;
    private String issuedTo; // student name or empty

    public Book(String id, String title, String author) {
        this.id = id;
        this.title = title;
        this.author = author;
        this.issued = false;
        this.issuedTo = "";
    }

    public Book(String id, String title, String author, boolean issued, String issuedTo) {
        this.id = id;
        this.title = title;
        this.author = author;
        this.issued = issued;
        this.issuedTo = issuedTo == null ? "" : issuedTo;
    }

    public String getId() { return id; }
    public String getTitle() { return title; }
    public String getAuthor() { return author; }
    public boolean isIssued() { return issued; }
    public String getIssuedTo() { return issuedTo; }

    public void setIssued(boolean issued) { this.issued = issued; }
    public void setIssuedTo(String issuedTo) { this.issuedTo = issuedTo == null ? "" : issuedTo; }

    // serialize to a line for file storage
    public String serialize() {
        return escape(id) + "|" + escape(title) + "|" + escape(author) + "|" + (issued ? "1" : "0") + "|" + escape(issuedTo);
    }

    // basic escaping: replace '|' and '\n' with placeholders
    private String escape(String s) {
        if (s == null) return "";
        return s.replace("|", "\\p").replace("\n", "\\n");
    }

    // unescape
    private static String unescape(String s) {
        if (s == null) return "";
        return s.replace("\\p", "|").replace("\\n", "\n");
    }

    public static Book deserialize(String line) {
        String[] parts = line.split("\\|", -1);
        if (parts.length < 5) return null;
        String id = unescape(parts[0]);
        String title = unescape(parts[1]);
        String author = unescape(parts[2]);
        boolean issued = "1".equals(parts[3]);
        String issuedTo = unescape(parts[4]);
        return new Book(id, title, author, issued, issuedTo);
    }
}

class Library {
    private java.util.List<Book> books = new ArrayList<>();

    public synchronized void addBook(Book b) {
        books.add(b);
    }

    public synchronized java.util.List<Book> getBooks() {
        return new ArrayList<>(books);
    }

    public synchronized Book findById(String id) {
        for (Book b : books) if (b.getId().equals(id)) return b;
        return null;
    }

    public synchronized boolean issueBook(String id, String studentName) {
        Book b = findById(id);
        if (b == null) return false;
        if (b.isIssued()) return false;
        b.setIssued(true);
        b.setIssuedTo(studentName == null ? "" : studentName);
        return true;
    }

    public synchronized boolean returnBook(String id) {
        Book b = findById(id);
        if (b == null) return false;
        if (!b.isIssued()) return false;
        b.setIssued(false);
        b.setIssuedTo("");
        return true;
    }

    public synchronized void saveToFile(File f) throws IOException {
        try (BufferedWriter bw = new BufferedWriter(new FileWriter(f))) {
            for (Book b : books) {
                bw.write(b.serialize());
                bw.newLine();
            }
        }
    }

    public synchronized void loadFromFile(File f) throws IOException {
        books.clear();
        if (!f.exists()) return;
        try (BufferedReader br = new BufferedReader(new FileReader(f))) {
            String line;
            while ((line = br.readLine()) != null) {
                if (line.trim().isEmpty()) continue;
                Book b = Book.deserialize(line);
                if (b != null) books.add(b);
            }
        }
    }
}

public class LibraryManagementSystem {
    private JFrame frame;
    private JTable table;
    private DefaultTableModel model;
    private Library library = new Library();
    private final File dataFile = new File("library.txt");

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            LibraryManagementSystem app = new LibraryManagementSystem();
            app.createAndShowGUI();
        });
    }

    private void createAndShowGUI() {
        frame = new JFrame("Library Management System");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setSize(800, 500);
        frame.setLocationRelativeTo(null);

        model = new DefaultTableModel(new Object[]{"ID", "Title", "Author", "Issued", "Issued To"}, 0) {
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        table = new JTable(model);
        table.setFillsViewportHeight(true);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

        JScrollPane scrollPane = new JScrollPane(table);

        JPanel buttonPanel = new JPanel();
        JButton addBtn = new JButton("Add Book");
        JButton issueBtn = new JButton("Issue Book");
        JButton returnBtn = new JButton("Return Book");
        JButton saveBtn = new JButton("Save");
        JButton loadBtn = new JButton("Load");
        JButton exitBtn = new JButton("Exit");

        buttonPanel.add(addBtn);
        buttonPanel.add(issueBtn);
        buttonPanel.add(returnBtn);
        buttonPanel.add(saveBtn);
        buttonPanel.add(loadBtn);
        buttonPanel.add(exitBtn);

        frame.getContentPane().setLayout(new BorderLayout(10, 10));
        frame.getContentPane().add(scrollPane, BorderLayout.CENTER);
        frame.getContentPane().add(buttonPanel, BorderLayout.SOUTH);

        // Actions
        addBtn.addActionListener(e -> onAddBook());
        issueBtn.addActionListener(e -> onIssueBook());
        returnBtn.addActionListener(e -> onReturnBook());
        saveBtn.addActionListener(e -> onSave());
        loadBtn.addActionListener(e -> onLoad());
        exitBtn.addActionListener(e -> onExit());

        // Load existing data automatically on start
        try {
            library.loadFromFile(dataFile);
            refreshTable();
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(frame, "Failed to load data: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }

        frame.setVisible(true);
    }

    private void refreshTable() {
        SwingUtilities.invokeLater(() -> {
            model.setRowCount(0);
            for (Book b : library.getBooks()) {
                model.addRow(new Object[]{b.getId(), b.getTitle(), b.getAuthor(), b.isIssued() ? "Yes" : "No", b.getIssuedTo()});
            }
        });
    }

    private void onAddBook() {
        JTextField idField = new JTextField();
        JTextField titleField = new JTextField();
        JTextField authorField = new JTextField();
        Object[] message = {
            "Book ID:", idField,
            "Title:", titleField,
            "Author:", authorField
        };
        int option = JOptionPane.showConfirmDialog(frame, message, "Add New Book", JOptionPane.OK_CANCEL_OPTION);
        if (option == JOptionPane.OK_OPTION) {
            String id = idField.getText().trim();
            String title = titleField.getText().trim();
            String author = authorField.getText().trim();
            if (id.isEmpty() || title.isEmpty() || author.isEmpty()) {
                JOptionPane.showMessageDialog(frame, "All fields are required.", "Validation", JOptionPane.WARNING_MESSAGE);
                return;
            }
            if (library.findById(id) != null) {
                JOptionPane.showMessageDialog(frame, "A book with this ID already exists.", "Duplicate ID", JOptionPane.WARNING_MESSAGE);
                return;
            }
            library.addBook(new Book(id, title, author));
            refreshTable();
        }
    }

    private void onIssueBook() {
        String id = JOptionPane.showInputDialog(frame, "Enter Book ID to issue:");
        if (id == null) return; // cancelled
        id = id.trim();
        if (id.isEmpty()) {
            JOptionPane.showMessageDialog(frame, "Book ID cannot be empty.", "Validation", JOptionPane.WARNING_MESSAGE);
            return;
        }
        Book b = library.findById(id);
        if (b == null) {
            JOptionPane.showMessageDialog(frame, "Book not found.", "Not Found", JOptionPane.ERROR_MESSAGE);
            return;
        }
        if (b.isIssued()) {
            JOptionPane.showMessageDialog(frame, "Book is already issued to: " + b.getIssuedTo(), "Already Issued", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        String student = JOptionPane.showInputDialog(frame, "Enter Student name:");
        if (student == null) return;
        student = student.trim();
        if (student.isEmpty()) {
            JOptionPane.showMessageDialog(frame, "Student name cannot be empty.", "Validation", JOptionPane.WARNING_MESSAGE);
            return;
        }
        boolean ok = library.issueBook(id, student);
        if (ok) {
            refreshTable();
            JOptionPane.showMessageDialog(frame, "Book issued successfully.", "Success", JOptionPane.INFORMATION_MESSAGE);
        } else {
            JOptionPane.showMessageDialog(frame, "Failed to issue book.", "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void onReturnBook() {
        String id = JOptionPane.showInputDialog(frame, "Enter Book ID to return:");
        if (id == null) return; // cancelled
        id = id.trim();
        if (id.isEmpty()) {
            JOptionPane.showMessageDialog(frame, "Book ID cannot be empty.", "Validation", JOptionPane.WARNING_MESSAGE);
            return;
        }
        Book b = library.findById(id);
        if (b == null) {
            JOptionPane.showMessageDialog(frame, "Book not found.", "Not Found", JOptionPane.ERROR_MESSAGE);
            return;
        }
        if (!b.isIssued()) {
            JOptionPane.showMessageDialog(frame, "Book is not currently issued.", "Not Issued", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        int confirm = JOptionPane.showConfirmDialog(frame, "Return book '" + b.getTitle() + "' (ID: " + b.getId() + ")?", "Confirm Return", JOptionPane.YES_NO_OPTION);
        if (confirm != JOptionPane.YES_OPTION) return;
        boolean ok = library.returnBook(id);
        if (ok) {
            refreshTable();
            JOptionPane.showMessageDialog(frame, "Book returned successfully.", "Success", JOptionPane.INFORMATION_MESSAGE);
        } else {
            JOptionPane.showMessageDialog(frame, "Failed to return book.", "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void onSave() {
        try {
            library.saveToFile(dataFile);
            JOptionPane.showMessageDialog(frame, "Data saved to " + dataFile.getAbsolutePath(), "Saved", JOptionPane.INFORMATION_MESSAGE);
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(frame, "Failed to save data: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void onLoad() {
        try {
            library.loadFromFile(dataFile);
            refreshTable();
            JOptionPane.showMessageDialog(frame, "Data loaded from " + dataFile.getAbsolutePath(), "Loaded", JOptionPane.INFORMATION_MESSAGE);
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(frame, "Failed to load data: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void onExit() {
        int confirm = JOptionPane.showConfirmDialog(frame, "Do you want to save before exiting?", "Exit", JOptionPane.YES_NO_CANCEL_OPTION);
        if (confirm == JOptionPane.CANCEL_OPTION) return;
        if (confirm == JOptionPane.YES_OPTION) {
            try {
                library.saveToFile(dataFile);
            } catch (IOException ex) {
                // ignore but notify
                JOptionPane.showMessageDialog(frame, "Failed to save data: " + ex.getMessage(), "Warning", JOptionPane.WARNING_MESSAGE);
            }
        }
        frame.dispose();
        System.exit(0);
    }
}
