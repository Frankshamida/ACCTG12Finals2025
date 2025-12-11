import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

/**
 * The Account class represents a single financial account in the system.
 * Each account has:
 *  - A name (e.g., "Cash", "Sales Revenue")
 *  - An account type (ASSET, LIABILITY, EQUITY, INCOME, EXPENSE)
 *  - A running balance
 *
 * It also contains a static list of sample accounts used throughout the system.
 */
public class Account {

    private String name;        // Account name
    private String type;        // Account type category
    private double balance;     // Current balance of the account

    /**
     * STATIC ObservableList storing all account objects.
     * This allows JavaFX tables to update automatically when account balances change.
     */
    private static final ObservableList<Account> accounts = FXCollections.observableArrayList();

    /**
     * Constructor: Creates a new account.
     *
     * @param name     account name
     * @param type     account type (ASSET, LIABILITY, EQUITY, INCOME, EXPENSE)
     * @param balance  starting balance
     */
    public Account(String name, String type, double balance) {
        this.name = name;
        this.type = type;
        this.balance = balance;
    }

    // -------------------- Simple Getters & Setter --------------------
    public String getName() { return name; }
    public String getType() { return type; }
    public double getBalance() { return balance; }

    public void setBalance(double balance) { this.balance = balance; }

    // -------------------- Transaction Logic --------------------
    /**
     * Applies a debit or credit transaction to this account.
     *
     * ACCOUNTING RULES APPLIED HERE:
     *
     * ASSET and EXPENSE:
     *     - Debit increases
     *     - Credit decreases
     *
     * LIABILITY, EQUITY, and INCOME:
     *     - Credit increases
     *     - Debit decreases
     *
     * @param amount   monetary value to apply
     * @param isDebit  TRUE = debit entry, FALSE = credit entry
     */
    public void applyTransaction(double amount, boolean isDebit) {

        switch (type.toUpperCase()) {

            // Accounts with normal DEBIT balance
            case "ASSET":
            case "EXPENSE":
                if (isDebit) {
                    balance += amount;   // Debit increases these accounts
                } else {
                    balance -= amount;   // Credit decreases these accounts
                }
                break;

            // Accounts with normal CREDIT balance
            case "LIABILITY":
            case "EQUITY":
            case "INCOME":
                if (isDebit) {
                    balance -= amount;   // Debit decreases these accounts
                } else {
                    balance += amount;   // Credit increases these accounts
                }
                break;

            default:
                System.out.println("Unknown account type: " + type);
        }
    }

    // -------------------- Static Account Loader --------------------
    /**
     * Returns the list of system accounts.
     * If the list is empty, it loads predefined sample accounts.
     *
     * These accounts represent a basic chart of accounts for a small business.
     *
     * @return list of all accounts
     */
    public static ObservableList<Account> getAccounts() {

        if (accounts.isEmpty()) {
            accounts.addAll(
                new Account("Cash", "ASSET", 0.00),
                new Account("Accounts Receivable", "ASSET", 0.00),
                new Account("Prepaid Expenses", "ASSET", 0.00),
                new Account("Equipment", "ASSET", 0.00),
                new Account("Inventory", "ASSET", 0.00),

                new Account("Accounts Payable", "LIABILITY", 0.00),
                new Account("Notes Payable", "LIABILITY", 0.00),

                new Account("Owner's Capital", "EQUITY", 0.00),

                new Account("Sales Revenue", "INCOME", 0.00),
                new Account("Service Revenue", "INCOME", 0.00),

                new Account("Cost of Goods", "EXPENSE", 0.00),
                new Account("Rent Expense", "EXPENSE", 0.00),
                new Account("Salaries Expense", "EXPENSE", 0.00),
                new Account("Utilities Expense", "EXPENSE", 0.00)
            );
        }

        return accounts;
    }
}
