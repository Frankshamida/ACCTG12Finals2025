import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import java.io.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * The AccountingData class acts as the SHARED DATA MANAGER for the entire system.
 *
 * Responsibilities:
 *  • Store all transactions in one central ObservableList.
 *  • Load transactions from a CSV file.
 *  • Save transactions to a CSV file.
 *  • Parse dates using multiple possible formats.
 *
 * This allows all scenes (Journal, Ledger, Balance Sheet, etc.) to access the same data.
 */
public class AccountingData {

    /**
     * Central in-memory storage for all transactions.
     * ObservableList allows automatic UI updates in JavaFX tables.
     */
    private static final ObservableList<Transaction> transactions = FXCollections.observableArrayList();

    /**
     * Multiple supported date formats.
     * The CSV file may use various date styles, so the system attempts all.
     */
    public static final DateTimeFormatter[] DATE_FORMATS = new DateTimeFormatter[]{
        DateTimeFormatter.ofPattern("yyyy-MM-dd"),
        DateTimeFormatter.ofPattern("yyyy-M-d"),
        DateTimeFormatter.ofPattern("MM/dd/yyyy"),
        DateTimeFormatter.ofPattern("M/d/yyyy"),
        DateTimeFormatter.ofPattern("dd-MM-yyyy"),
        DateTimeFormatter.ofPattern("d-M-yyyy")
    };

    /** Returns the shared transaction list */
    public static ObservableList<Transaction> getTransactions() {
        return transactions;
    }

    /**
     * Adds a new transaction to the shared list.
     * Newest transactions are added at index 0 to display them first.
     */
    public static void addTransaction(Transaction t) {
        transactions.add(0, t);
    }

    /**
     * Loads transactions from a CSV file.
     * Steps:
     *  1. Clear current transaction list.
     *  2. Read each line of the CSV.
     *  3. Parse date using multiple patterns.
     *  4. Convert each line into a Transaction object.
     *  5. Refill the ObservableList.
     *
     * @param file CSV file selected by the user
     */
    public static void loadFromCSV(File file) {
        transactions.clear();

        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {

            reader.readLine(); // Skip header: "Date,Description,..."

            String line;
            while ((line = reader.readLine()) != null) {

                String[] parts = line.split(",");
                if (parts.length < 5) continue; // skip invalid lines

                // Parse date using supported formats
                LocalDate date = parseDate(parts[0].trim());
                if (date == null) continue; // skip if date cannot be read

                String desc = parts[1].trim();
                String debit = parts[2].trim();
                String credit = parts[3].trim();
                double amount = Double.parseDouble(parts[4].trim());

                transactions.add(
                    new Transaction(date, desc, debit, credit, amount)
                );
            }

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    /**
     * Saves all transactions to a CSV file.
     * Writes:
     *  • Column header
     *  • Each transaction on a new line
     *
     * @param file CSV file to write into
     */
    public static void saveToCSV(File file) {

        try (PrintWriter writer = new PrintWriter(new FileWriter(file))) {

            // Write CSV header
            writer.println("Date,Description,Debit Account,Credit Account,Amount");

            // Write each transaction
            for (Transaction t : transactions) {
                writer.printf("%s,%s,%s,%s,%.2f%n",
                        t.getDate(),
                        t.getDescription(),
                        t.getDebitAccount(),
                        t.getCreditAccount(),
                        t.getAmount());
            }

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    /**
     * Attempts to parse a date string using multiple acceptable formats.
     *
     * This improves compatibility with CSV files that may use:
     *   - YYYY-MM-DD
     *   - MM/DD/YYYY
     *   - DD-MM-YYYY
     *   - or variations without leading zeros.
     *
     * @param text date text from the CSV file
     * @return LocalDate if parsed, null if not recognized
     */
    public static LocalDate parseDate(String text) {

        for (DateTimeFormatter fmt : DATE_FORMATS) {
            try {
                return LocalDate.parse(text, fmt);
            } catch (DateTimeParseException ignored) {
                // Try next format
            }
        }

        System.err.println("Unrecognized date format: " + text);
        return null; // return null if all formats fail
    }
}
