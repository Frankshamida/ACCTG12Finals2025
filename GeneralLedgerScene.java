import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import java.io.*;
import java.text.DecimalFormat;
import java.time.LocalDate;
import java.util.*;

/**
 * GeneralLedgerScene.java
 *
 * Purpose:
 *  - Display the General Ledger: a list of ledger entries with date, description,
 *    debit account, credit account, amount and a running balance (for display).
 *  - Provide CSV load/save actions that append transactions (do NOT clear existing transactions).
 *  - Keep the ledger data viewable by account (combo filter).
 *
 * Technical notes:
 *  - ledgerData is a view-model (ObservableList<LedgerEntry>) used by the TableView.
 *  - updateLedgerData() rebuilds the ledger view from Transaction.STORE (newest first).
 *  - CSV loading appends rows into Transaction.STORE and then calls updateLedgerData()
 *    to keep a live sync between transactions and ledger UI.
 *  - Balances are computed per account using double arithmetic and a sign rule:
 *      - For ASSET and EXPENSE accounts: debits increase, credits decrease
 *      - For LIABILITY, EQUITY, INCOME accounts: credits increase, debits decrease
 *  - Date parsing relies on AccountingData.parseDate(...) (see AccountingData.java).
 *
 * Connected files / dependencies:
 *  - Transaction.java
 *      - public static final ObservableList<Transaction> STORE
 *      - Transaction constructor: Transaction(LocalDate date, String description, String debit, String credit, double amount)
 *      - Getters used: getDate(), getDescription(), getDebitAccount(), getCreditAccount(), getAmount()
 *      - Method used elsewhere: Transaction.addTransaction(...)
 *  - Account.java
 *      - public static ObservableList<Account> getAccounts()
 *      - Account methods: getName(), getType(), getBalance(), setBalance(), applyTransaction(...)
 *  - AccountingData.java
 *      - public static LocalDate parseDate(String)
 *      - (Optional) other shared CSV helpers if centralized
 *  - TransactionsScene.java, AccountsScene.java, GeneralJournalScene.java, BalanceSheetScene.java
 *      - Navigation and UI consistency; create(stage) methods are referenced to refresh views.
 *
 * Keep CSV loads append-only so you keep full history (as requested).
 */
public class GeneralLedgerScene {

    private static TableView<LedgerEntry> ledgerTable;
    private static final ObservableList<LedgerEntry> ledgerData = FXCollections.observableArrayList();

    /**
     * Build and return the General Ledger Scene.
     * Wires header/sidebar, table columns, filter combobox and initial data load.
     */
    public static Scene create(Stage stage) {
        VBox sidebar = buildSidebar(stage);
        HBox header = buildHeader(stage);

        Label title = new Label("📁 General Ledger");
        title.setFont(Font.font("Arial", FontWeight.BOLD, 26));
        title.setTextFill(Color.web("#2f5d32"));

        // ----- Table setup -----
        ledgerTable = new TableView<>();
        ledgerTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        ledgerTable.setPrefHeight(450);

        TableColumn<LedgerEntry, String> dateCol = new TableColumn<>("Date");
        dateCol.setCellValueFactory(cell -> cell.getValue().dateProperty());
        dateCol.setMinWidth(120);

        TableColumn<LedgerEntry, String> descCol = new TableColumn<>("Description");
        descCol.setCellValueFactory(cell -> cell.getValue().descriptionProperty());
        descCol.setMinWidth(200);

        TableColumn<LedgerEntry, String> debitAccCol = new TableColumn<>("Debit Account");
        debitAccCol.setCellValueFactory(cell -> cell.getValue().debitAccountProperty());
        debitAccCol.setMinWidth(180);

        TableColumn<LedgerEntry, String> creditAccCol = new TableColumn<>("Credit Account");
        creditAccCol.setCellValueFactory(cell -> cell.getValue().creditAccountProperty());
        creditAccCol.setMinWidth(180);

        TableColumn<LedgerEntry, String> amountCol = new TableColumn<>("Amount");
        amountCol.setCellValueFactory(cell -> cell.getValue().amountProperty());
        amountCol.setMinWidth(120);
        amountCol.setStyle("-fx-alignment: CENTER-LEFT;");

        TableColumn<LedgerEntry, String> balanceCol = new TableColumn<>("Balance");
        balanceCol.setCellValueFactory(cell -> cell.getValue().balanceProperty());
        balanceCol.setMinWidth(120);
        balanceCol.setStyle("-fx-alignment: CENTER-LEFT;");

        ledgerTable.getColumns().addAll(dateCol, descCol, debitAccCol, creditAccCol, amountCol, balanceCol);

        // ----- Load data into ledger view -----
        updateLedgerData();

        // ----- Account filter -----
        Label filterLabel = new Label("View ledger for:");
        ComboBox<String> accountFilter = new ComboBox<>();
        accountFilter.getItems().add("All Accounts");
        // Add accounts with "[TYPE]" suffix like "Cash [ASSET]" for readability
        accountFilter.getItems().addAll(
                Account.getAccounts().stream()
                        .map(a -> a.getName() + " [" + a.getType() + "]")
                        .toList()
        );
        accountFilter.setValue("All Accounts");

        accountFilter.setOnAction(e -> {
            String selected = accountFilter.getValue();
            if (selected == null || selected.equals("All Accounts")) {
                ledgerTable.setItems(ledgerData);
            } else {
                // remove the " [TYPE]" part and trim
                String accountName = selected.replaceAll("\\s*\\[.*?\\]\\s*", "").trim();
                ledgerTable.setItems(
                        ledgerData.filtered(entry ->
                                entry.getDebitAccount().equals(accountName) ||
                                        entry.getCreditAccount().equals(accountName)
                        )
                );
            }
        });

        HBox filterBox = new HBox(10, filterLabel, accountFilter);
        filterBox.setAlignment(Pos.CENTER_LEFT);

        // ----- Layout center -----
        VBox centerBox = new VBox(15, title, filterBox, ledgerTable);
        centerBox.setPadding(new Insets(30));
        centerBox.setStyle(
                "-fx-background-color: white;" +
                        "-fx-border-color: #b5b5b5;" +
                        "-fx-border-radius: 10;" +
                        "-fx-background-radius: 10;"
        );
        centerBox.setAlignment(Pos.TOP_LEFT);

        // ----- Root layout -----
        BorderPane root = new BorderPane();
        root.setLeft(sidebar);
        root.setTop(header);
        root.setCenter(centerBox);
        BorderPane.setMargin(centerBox, new Insets(30));

        double width = (stage.getScene() != null) ? stage.getScene().getWidth() : 900;
        double height = (stage.getScene() != null) ? stage.getScene().getHeight() : 600;
        boolean wasMaximized = stage.isMaximized();

        Scene scene = new Scene(root, width, height);
        stage.setScene(scene);
        stage.setMaximized(wasMaximized);
        stage.show();

        return scene;
    }

    /* ---------------------------- LOGIC ---------------------------- */

    /**
     * Rebuild ledgerData from Transaction.STORE.
     * - Uses account types to compute sign rules for balances.
     * - Builds a running balance per-account using a Map<String,double>.
     * - Iterates transactions in chronological order (older -> newer) by reversing the store copy.
     *
     * Note: we compute balances per account and show a "display balance" (in this implementation,
     * we show the balance of the debit account or cash if involved). You can customize which
     * running balance to display per-row if you'd rather show per-account running balances in separate views.
     */
    public static void updateLedgerData() {
        ledgerData.clear();
        DecimalFormat df = new DecimalFormat("#,##0.00");

        // maps for account balances and account type lookup
        Map<String, Double> balances = new HashMap<>();
        Map<String, String> acctType = new HashMap<>();

        // Initialize maps using Account.getAccounts()
        for (Account a : Account.getAccounts()) {
            acctType.put(a.getName().toLowerCase(), a.getType().toUpperCase());
            balances.putIfAbsent(a.getName().toLowerCase(), 0.0);
        }

        // Copy store and iterate in chronological order (oldest first)
        List<Transaction> txs = new ArrayList<>(Transaction.STORE);
        Collections.reverse(txs); // Transaction.STORE is newest-first; reverse to process oldest->newest

        for (Transaction t : txs) {
            // Clean account labels (remove optional " [TYPE]" suffix)
            String cleanDebit = t.getDebitAccount().replaceAll("\\s*\\[.*?\\]\\s*", "").trim();
            String cleanCredit = t.getCreditAccount().replaceAll("\\s*\\[.*?\\]\\s*", "").trim();

            String dKey = cleanDebit.toLowerCase();
            String cKey = cleanCredit.toLowerCase();
            double amt = t.getAmount();

            // Determine account types (default to ASSET if unknown)
            String dType = acctType.getOrDefault(dKey, "ASSET");
            String cType = acctType.getOrDefault(cKey, "ASSET");

            // Apply sign rules:
            // For ASSET/EXPENSE: Debit increases, Credit decreases
            double dDelta = (dType.equals("ASSET") || dType.equals("EXPENSE")) ? amt : -amt;
            balances.put(dKey, balances.getOrDefault(dKey, 0.0) + dDelta);

            // For CREDIT side: ASSET/EXPENSE accounts decrease on credit; liabilities/equity/income increase on credit
            double cDelta = (cType.equals("ASSET") || cType.equals("EXPENSE")) ? -amt : amt;
            balances.put(cKey, balances.getOrDefault(cKey, 0.0) + cDelta);

            // Determine which account's balance to display for this row.
            // This example shows 'cash' balance if either side involves cash, otherwise shows debit account balance.
            String displayAccountKey = (dKey.equals("cash") || cKey.equals("cash")) ? "cash" : dKey;
            double displayBal = balances.getOrDefault(displayAccountKey, 0.0);

            // Add ledger row (amount and formatted running balance)
            ledgerData.add(new LedgerEntry(
                    t.getDate().toString(),
                    t.getDescription(),
                    cleanDebit,
                    cleanCredit,
                    FormatUtils.formatCurrency(amt),
                    FormatUtils.formatCurrency(displayBal)
            ));
        }

        if (ledgerTable != null) ledgerTable.refresh();
    }

    /* ---------------------------- CSV LOAD/SAVE ---------------------------- */

    /**
     * Load CSV and append transactions into Transaction.STORE (append mode).
     * CSV expected columns: Date,Description,Debit,Credit,Amount
     *
     * Important: we DO NOT clear Transaction.STORE here (preserves history).
     * After loading, ledger and TransactionsScene are refreshed.
     */
    private static void loadCSV(Stage stage) {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Open Ledger CSV");
        fileChooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV Files", "*.csv"));
        File file = fileChooser.showOpenDialog(stage);
        if (file == null) return;

        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line;
            reader.readLine(); // skip header (if present)
            int added = 0;
            while ((line = reader.readLine()) != null) {
                String[] parts = line.split(",", -1);
                if (parts.length >= 5) {
                    LocalDate date = AccountingData.parseDate(parts[0].trim());
                    if (date == null) continue; // skip invalid date
                    String desc = parts[1].trim();
                    String debit = parts[2].trim();
                    String credit = parts[3].trim();
                    double amount;
                    try {
                        amount = Double.parseDouble(parts[4].trim().replaceAll(",", ""));
                    } catch (NumberFormatException ex) {
                        continue; // skip invalid amount
                    }

                    // Append to global transaction store (keeps the history)
                    Transaction.addTransaction(new Transaction(date, desc, debit, credit, amount));
                    added++;
                }
            }

            // Recompute ledger data and refresh other UI scenes to keep everything in sync
            updateLedgerData();

            // Ideally, instead of calling create(stage) for other scenes (which recreates UI),
            // you'd call methods to refresh their TableViews. For simplicity we recreate:
            TransactionsScene.create(stage);
            AccountsScene.create(stage);
            GeneralJournalScene.create(stage);
            BalanceSheetScene.create(stage);

            showInfo("CSV Loaded", added + " new transactions added successfully!");
        } catch (Exception ex) {
            showError("Error loading CSV", ex.getMessage());
        }
    }

    /**
     * Save all transactions to CSV.
     * Writes Transaction.STORE out in its current order (newest-first). If you prefer oldest-first,
     * iterate a reversed copy.
     */
    private static void saveCSV(Stage stage) {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Save Ledger CSV");
        fileChooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV Files", "*.csv"));
        File file = fileChooser.showSaveDialog(stage);
        if (file == null) return;

        try (BufferedWriter writer = new BufferedWriter(new FileWriter(file))) {
            writer.write("Date,Description,Debit,Credit,Amount");
            writer.newLine();
            for (Transaction tx : Transaction.STORE) {
                writer.write(tx.getDate() + "," +
                        escapeCsv(tx.getDescription()) + "," +
                        escapeCsv(tx.getDebitAccount()) + "," +
                        escapeCsv(tx.getCreditAccount()) + "," +
                        tx.getAmount());
                writer.newLine();
            }
            showInfo("CSV Saved", "Ledger CSV saved successfully!");
        } catch (IOException e) {
            showError("Error saving CSV", e.getMessage());
        }
    }

    // Simple CSV escaping (wrap in quotes and double any quotes inside)
    private static String escapeCsv(String val) {
        if (val == null) return "";
        if (val.contains(",") || val.contains("\"") || val.contains("\n")) {
            val = val.replace("\"", "\"\"");
            return "\"" + val + "\"";
        }
        return val;
    }

    /* ---------------------------- SIDEBAR ---------------------------- */

    private static VBox buildSidebar(Stage stage) {
        VBox sidebar = new VBox(16);
        sidebar.setPadding(new Insets(40, 20, 40, 20));
        sidebar.setStyle("-fx-background-color: #2f5d32;");
        sidebar.setPrefWidth(200);

        Button btnNew = new Button("➕ New Transaction");
        Button btnTransactions = new Button("📜 Transactions");
        Button btnAccounts = new Button("💰 Accounts");
        Button btnJournal = new Button("📘 General Journal");
        Button btnLedger = new Button("📁 General Ledger");
        Button btnBalance = new Button("⚖ Balance Sheet");

        Button[] buttons = {btnNew, btnTransactions, btnAccounts, btnJournal, btnLedger, btnBalance};

        for (Button b : buttons) {
            b.setMaxWidth(Double.MAX_VALUE);
            b.setPrefHeight(48);
            b.setFont(Font.font("Arial", FontWeight.BOLD, 15));
            b.setStyle("-fx-background-color: white; -fx-text-fill: black; -fx-background-radius: 16;");
            b.setOnMouseEntered(ev -> b.setStyle("-fx-background-color: #dcedc8; -fx-background-radius: 16;"));
            b.setOnMouseExited(ev -> b.setStyle("-fx-background-color: white; -fx-background-radius: 16;"));
        }

        btnNew.setOnAction(e -> stage.setScene(NewTransactionScene.create(stage)));
        btnTransactions.setOnAction(e -> stage.setScene(TransactionsScene.create(stage)));
        btnAccounts.setOnAction(e -> stage.setScene(AccountsScene.create(stage)));
        btnJournal.setOnAction(e -> stage.setScene(GeneralJournalScene.create(stage)));
        btnLedger.setOnAction(e -> stage.setScene(GeneralLedgerScene.create(stage)));
        btnBalance.setOnAction(e -> stage.setScene(BalanceSheetScene.create(stage)));

        sidebar.getChildren().addAll(buttons);
        return sidebar;
    }

    /* ---------------------------- HEADER ---------------------------- */

    private static HBox buildHeader(Stage stage) {
        HBox header = new HBox();
        header.setPadding(new Insets(15, 20, 15, 20));
        header.setStyle("-fx-background-color: #4a8f4f;");
        header.setAlignment(Pos.CENTER_LEFT);
        header.setSpacing(20);

        VBox titleBox = new VBox(2);
        Label title = new Label("Accounting System");
        title.setTextFill(Color.WHITE);
        title.setFont(Font.font("Arial", FontWeight.BOLD, 22));
        Label subtitle = new Label(" Where your account is safe & sound!");
        subtitle.setTextFill(Color.WHITE);
        subtitle.setFont(Font.font("Arial", 12));
        titleBox.getChildren().addAll(title, subtitle);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        // ----- Buttons -----
        Button btnLoad = new Button("📂 Load CSV");
        Button btnSave = new Button("💾 Save CSV");
        Button btnAbout = new Button("❓ About");

        // Style all buttons consistently
        Button[] headerButtons = {btnLoad, btnSave, btnAbout};
        for (Button b : headerButtons) {
            b.setFont(Font.font("Arial", FontWeight.BOLD, 13));
            b.setStyle("-fx-background-color: white; -fx-text-fill: #2f5d32; -fx-background-radius: 10; -fx-cursor: hand;");
            b.setOnMouseEntered(e -> b.setStyle("-fx-background-color: #c8e6c9; -fx-text-fill: #2f5d32; -fx-background-radius: 10; -fx-cursor: hand;"));
            b.setOnMouseExited(e -> b.setStyle("-fx-background-color: white; -fx-text-fill: #2f5d32; -fx-background-radius: 10; -fx-cursor: hand;"));
        }

        HBox buttonsBox = new HBox(10, btnLoad, btnSave, btnAbout);
        buttonsBox.setAlignment(Pos.CENTER_RIGHT);

        // ----- Button Actions -----
        btnLoad.setOnAction(e -> loadCSV(stage));
        btnSave.setOnAction(e -> saveCSV(stage));
        btnAbout.setOnAction(e -> {
            Alert alert = new Alert(Alert.AlertType.INFORMATION);
            alert.setTitle("About This System");
            alert.setHeaderText("📘 Accounting System");
            alert.setContentText(
                    "This system was developed for educational purposes.\n\n" +
                            "It helps users record and manage financial transactions easily, reduces errors, and provides a clear view of financial records.\n\n" +
                            "👥 Team Members:\n" +
                            "- Ave Marie Abos\n" +
                            "- Hazel Mae Calvo\n" +
                            "- Jean Mariel Enseñales\n" +
                            "- Frank Dweezel Gomez\n" +
                            "- Francis Justin Ingalls\n" +
                            "- Joshua Miguel Lerio\n" +
                            "- Jerrylyn Mae Montejo\n" +
                            "- Justine Jake Ruelan\n" +
                            "- Eides Jun Sapugay\n" +
                            "- Laurence Vergara"
            );
            alert.showAndWait();
        });

        header.getChildren().addAll(titleBox, spacer, buttonsBox);
        return header;
    }

    /* ---------------------------- UTIL ---------------------------- */

    private static void showInfo(String title, String msg) {
        Alert a = new Alert(Alert.AlertType.INFORMATION);
        a.setTitle(title);
        a.setHeaderText(null);
        a.setContentText(msg);
        a.showAndWait();
    }

    private static void showError(String title, String msg) {
        Alert a = new Alert(Alert.AlertType.ERROR);
        a.setTitle(title);
        a.setHeaderText(null);
        a.setContentText(msg);
        a.showAndWait();
    }

    /* ---------------------------- MODEL ---------------------------- */

    public static class LedgerEntry {
        private final javafx.beans.property.SimpleStringProperty date;
        private final javafx.beans.property.SimpleStringProperty description;
        private final javafx.beans.property.SimpleStringProperty debitAccount;
        private final javafx.beans.property.SimpleStringProperty creditAccount;
        private final javafx.beans.property.SimpleStringProperty amount;
        private final javafx.beans.property.SimpleStringProperty balance;

        public LedgerEntry(String date, String description, String debitAccount,
                           String creditAccount, String amount, String balance) {
            this.date = new javafx.beans.property.SimpleStringProperty(date);
            this.description = new javafx.beans.property.SimpleStringProperty(description);
            this.debitAccount = new javafx.beans.property.SimpleStringProperty(debitAccount);
            this.creditAccount = new javafx.beans.property.SimpleStringProperty(creditAccount);
            this.amount = new javafx.beans.property.SimpleStringProperty(amount);
            this.balance = new javafx.beans.property.SimpleStringProperty(balance);
        }

        public javafx.beans.property.StringProperty dateProperty() { return date; }
        public javafx.beans.property.StringProperty descriptionProperty() { return description; }
        public javafx.beans.property.StringProperty debitAccountProperty() { return debitAccount; }
        public javafx.beans.property.StringProperty creditAccountProperty() { return creditAccount; }
        public javafx.beans.property.StringProperty amountProperty() { return amount; }
        public javafx.beans.property.StringProperty balanceProperty() { return balance; }

        public String getDebitAccount() { return debitAccount.get(); }
        public String getCreditAccount() { return creditAccount.get(); }
    }
}
