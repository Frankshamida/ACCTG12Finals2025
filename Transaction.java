import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import java.time.LocalDate;
import java.text.DecimalFormat;

/*
 * The Transaction class represents a single accounting entry
 * containing date, description, debit account, credit account, and amount.
 * 
 * It also maintains a static ObservableList that stores all transactions,
 * which is useful for automatically updating JavaFX Tables.
 */
public class Transaction {

    private LocalDate date;          // The date of the transaction
    private String description;      // Summary or label describing the transaction
    private String debitAccount;     // Account receiving the debit entry
    private String creditAccount;    // Account receiving the credit entry
    private double amount;           // Monetary value for the transaction

    /*
     * STATIC ObservableList to store all transactions in memory.
     *
     * - FXCollections.observableArrayList() → makes the list auto-update in TableViews
     * - Newest entries are added at index 0 (top of the list)
     */
    public static final ObservableList<Transaction> STORE = FXCollections.observableArrayList();

    /*
     * Constructor: creates a new Transaction object.
     *
     * @param date           the date the transaction occurred
     * @param description    short explanation of the transaction
     * @param debitAccount   account that is debited
     * @param creditAccount  account that is credited
     * @param amount         value of the transaction
     */
    public Transaction(LocalDate date, String description, String debitAccount, String creditAccount, double amount) {

        this.date = date;
        this.description = description;
        this.debitAccount = debitAccount;
        this.creditAccount = creditAccount;
        this.amount = amount;
    }

    /*
     * Adds a transaction to the STORE list with newest-first order.
     * 
     * - Using index 0 ensures recent transactions appear at the top.
     * - Useful for transaction history views.
     */
    public static void addTransaction(Transaction t) {
        STORE.add(0, t);
    }

    // ------------------ Getters ------------------
    public LocalDate getDate() { return date; }
    public String getDescription() { return description; }
    public String getDebitAccount() { return debitAccount; }
    public String getCreditAccount() { return creditAccount; }
    public double getAmount() { return amount; }

    /**
     * Formats the amount with comma separators and 2 decimal places.
     *
     * Example:
     *  - 1500 → "1,500.00"
     *  - 45.5 → "45.50"
     *
     * @return formatted string version of amount
     */
    // Format Amount with parentheses for negatives
    public String getFormattedAmount() {
        return FormatUtils.formatCurrency(amount);
    }

}
