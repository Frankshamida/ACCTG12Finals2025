import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import java.io.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.text.DecimalFormat;

/**
 * GeneralJournalScene.java
 *
 * Purpose:
 *  - Display a general journal view in a two-line format per transaction:
 *      1) Debit line: date, description, debit account, debit amount
 *      2) Credit line: empty date/description, credit account, credit amount
 *  - Provide CSV load/save for transactions (appends to Transaction.STORE).
 *  - Live-sync: listens to Transaction.STORE so the journal updates automatically when
 *    transactions are added (either from UI or from CSV loads).
 *
 * Technical notes:
 *  - journalData (ObservableList<JournalEntry>) is the TableView's backing list.
 *  - When Transaction.STORE changes, we call rebuildJournalFromTransactions() which
 *    clears and re-populates journalData from the canonical Transaction.STORE.
 *  - CSV parsing is conservative: it skips malformed rows, and supports several date formats
 *    via parseDate(...). Uses split(",", -1) and a simple escape function on save.
 *  - Amounts are formatted using DecimalFormat("#,##0.00") for consistent display.
 *
 * Connected files (dependencies) and used methods/fields:
 *  - Transaction.java
 *      - public static final ObservableList<Transaction> STORE
 *      - Constructor: new Transaction(LocalDate date, String description, String debit, String credit, double amount)
 *      - Getters used: getDate(), getDescription(), getDebitAccount(), getCreditAccount(), getAmount(), getFormattedAmount() (if present)
 *  - AccountsScene.java
 *      - (Optional) may react to Transaction.STORE changes to recalc balances
 *  - BalanceSheetScene.java, TransactionsScene.java, NewTransactionScene.java, GeneralLedgerScene.java
 *      - Navigation targets and UI consistency
 *  - AccountingData.java (optional)
 *      - If you centralize CSV load/save, parseDate etc. this scene can call it instead
 *
 * Usage:
 *  - Call GeneralJournalScene.create(stage) to show this UI.
 *  - The scene will auto-update as Transaction.addTransaction(...) is called elsewhere.
 */
public class GeneralJournalScene {

    // Table and backing data for the journal view
    private static TableView<JournalEntry> journalTable;
    private static final ObservableList<JournalEntry> journalData = FXCollections.observableArrayList();

    /**
     * Create the General Journal scene and return it.
     * This function wires the UI, sets up listeners and performs an initial build of the journal.
     */
    public static Scene create(Stage stage) {

        // ----- Sidebar and Header -----
        VBox sidebar = buildSidebar(stage);
        HBox header = buildHeader();

        // ----- Title -----
        Label title = new Label("📘 General Journal");
        title.setFont(Font.font("Arial", FontWeight.BOLD, 26));
        title.setTextFill(Color.web("#2f5d32"));

        // ----- Table -----
        journalTable = new TableView<>();
        journalTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        journalTable.setPrefHeight(450);

        TableColumn<JournalEntry, String> dateCol = new TableColumn<>("Date");
        dateCol.setCellValueFactory(cell -> cell.getValue().dateProperty());
        dateCol.setMinWidth(120);

        TableColumn<JournalEntry, String> descCol = new TableColumn<>("Description");
        descCol.setCellValueFactory(cell -> cell.getValue().descriptionProperty());
        descCol.setMinWidth(220);

        TableColumn<JournalEntry, String> accountCol = new TableColumn<>("Account");
        accountCol.setCellValueFactory(cell -> cell.getValue().accountProperty());
        accountCol.setMinWidth(220);

        TableColumn<JournalEntry, String> debitCol = new TableColumn<>("Debit");
        debitCol.setCellValueFactory(cell -> cell.getValue().debitProperty());
        debitCol.setMinWidth(150);
        debitCol.setStyle("-fx-alignment: CENTER-LEFT;");

        TableColumn<JournalEntry, String> creditCol = new TableColumn<>("Credit");
        creditCol.setCellValueFactory(cell -> cell.getValue().creditProperty());
        creditCol.setMinWidth(150);
        creditCol.setStyle("-fx-alignment: CENTER-LEFT;");

        journalTable.getColumns().addAll(dateCol, descCol, accountCol, debitCol, creditCol);
        journalTable.setItems(journalData);

        // ----- Center Box -----
        VBox centerBox = new VBox(15, title, journalTable);
        centerBox.setPadding(new Insets(30));
        centerBox.setStyle(
                "-fx-background-color: white;" +
                "-fx-border-color: #b5b5b5;" +
                "-fx-border-radius: 10;" +
                "-fx-background-radius: 10;"
        );
        centerBox.setAlignment(Pos.TOP_LEFT);

        // ----- Root Layout -----
        BorderPane root = new BorderPane();
        root.setLeft(sidebar);
        root.setTop(header);
        root.setCenter(centerBox);
        BorderPane.setMargin(centerBox, new Insets(30));

        // Preserve window state
        double width = (stage.getScene() != null) ? stage.getScene().getWidth() : 900;
        double height = (stage.getScene() != null) ? stage.getScene().getHeight() : 600;
        boolean wasMaximized = stage.isMaximized();

        Scene scene = new Scene(root, width, height);
        stage.setScene(scene);
        stage.setMaximized(wasMaximized);
        stage.show();

        // Build initial journal from existing transactions (if any)
        rebuildJournalFromTransactions();

        // Listen for Transaction.STORE changes so journal auto-updates (live sync)
        Transaction.STORE.addListener((ListChangeListener<Transaction>) change -> rebuildJournalFromTransactions());

        return scene;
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
            b.setOnMouseEntered(ev -> b.setStyle("-fx-background-color: #dcedc8; -fx-text-fill: black; -fx-background-radius: 16;"));
            b.setOnMouseExited(ev -> b.setStyle("-fx-background-color: white; -fx-text-fill: black; -fx-background-radius: 16;"));
        }

        // Navigation actions - assume these scenes exist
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

    private static HBox buildHeader() {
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

        // ----- Added Buttons -----
        Button btnLoad = new Button("📂 Load CSV");
        Button btnSave = new Button("💾 Save CSV");
        Button btnAbout = new Button("❓ About");

        Button[] headerButtons = {btnLoad, btnSave, btnAbout};
        for (Button b : headerButtons) {
            b.setFont(Font.font("Arial", FontWeight.BOLD, 13));
            b.setStyle("-fx-background-color: white; -fx-text-fill: #2f5d32; -fx-background-radius: 10;");
            b.setOnMouseEntered(e -> b.setStyle("-fx-background-color: #c8e6c9; -fx-text-fill: #2f5d32; -fx-background-radius: 10;"));
            b.setOnMouseExited(e -> b.setStyle("-fx-background-color: white; -fx-text-fill: #2f5d32; -fx-background-radius: 10;"));
        }

        // ----- About Button Popup -----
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

        HBox buttonBox = new HBox(10, btnLoad, btnSave, btnAbout);
        buttonBox.setAlignment(Pos.CENTER_RIGHT);

        header.getChildren().addAll(titleBox, spacer, buttonBox);

        // Wire load/save actions to behave like TransactionsScene but also sync journal
        btnLoad.setOnAction(e -> {
            Stage s = (Stage) header.getScene().getWindow();
            loadCSVForTransactions(s);
        });
        btnSave.setOnAction(e -> {
            Stage s = (Stage) header.getScene().getWindow();
            saveCSVForTransactions(s);
        });

        return header;
    }

    /* ---------------------------- CSV LOAD / SAVE ---------------------------- */

    /**
     * Load CSV and append transactions to Transaction.STORE.
     * CSV expected columns: date,description,debit,credit,amount
     * - Appends (does not clear) to preserve history.
     * - Performs basic header detection and simple validation.
     */
    private static void loadCSVForTransactions(Stage stage) {
        if (stage == null) return;

        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Open Transactions CSV");
        fileChooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV Files", "*.csv"));
        File file = fileChooser.showOpenDialog(stage);
        if (file == null) return;

        int added = 0;
        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            // Try to detect & skip header line
            reader.mark(8192);
            String first = reader.readLine();
            boolean hasHeader = first != null && first.toLowerCase().contains("date") && first.toLowerCase().contains("description");
            if (!hasHeader) {
                reader.reset(); // go back to start if no header
            }

            String line;
            while ((line = reader.readLine()) != null) {
                if (line.trim().isEmpty()) continue;
                String[] parts = line.split(",", -1);
                if (parts.length < 5) continue;

                String dateStr = parts[0].trim();
                String desc = parts[1].trim();
                String debit = parts[2].trim();
                String credit = parts[3].trim();
                String amountStr = parts[4].trim();

                LocalDate date = parseDate(dateStr);
                if (date == null) continue; // skip invalid date

                double amount;
                try {
                    amount = Double.parseDouble(amountStr.replaceAll(",", ""));
                } catch (NumberFormatException nfe) {
                    continue; // skip invalid amount
                }

                // Add to global transaction store
                Transaction.addTransaction(new Transaction(date, desc, debit, credit, amount));
                added++;
            }

            if (added > 0) {
                showInfo("CSV Loaded", added + " new transactions added successfully!");
            } else {
                showInfo("CSV Loaded", "No valid transactions were found in the CSV.");
            }
        } catch (Exception ex) {
            showError("Error loading CSV", ex.getMessage());
        }
    }

    /**
     * Save Transaction.STORE contents into a CSV file.
     * Uses basic escaping for fields that contain commas/quotes/newlines.
     */
    private static void saveCSVForTransactions(Stage stage) {
        if (stage == null) return;

        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Save Transactions CSV");
        fileChooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV Files", "*.csv"));
        File file = fileChooser.showSaveDialog(stage);
        if (file == null) return;

        try (BufferedWriter writer = new BufferedWriter(new FileWriter(file))) {
            // header
            writer.write("date,description,debit,credit,amount");
            writer.newLine();

            DecimalFormat df = new DecimalFormat("#.##");
            for (Transaction tx : Transaction.STORE) {
                writer.write(tx.getDate().toString() + "," +
                        escapeCsv(tx.getDescription()) + "," +
                        escapeCsv(tx.getDebitAccount()) + "," +
                        escapeCsv(tx.getCreditAccount()) + "," +
                        df.format(tx.getAmount()));
                writer.newLine();
            }
            showInfo("CSV Saved", "Transactions saved successfully.");
        } catch (IOException e) {
            showError("Error saving CSV", e.getMessage());
        }
    }

    private static String escapeCsv(String val) {
        if (val == null) return "";
        if (val.contains(",") || val.contains("\"") || val.contains("\n")) {
            val = val.replace("\"", "\"\"");
            return "\"" + val + "\"";
        }
        return val;
    }

    /* ---------------------------- JOURNAL LOGIC ---------------------------- */
    /**
     * Rebuild the journalData list from Transaction.STORE.
     * Each Transaction becomes two JournalEntry rows (debit line & credit line).
     * Note: this clears and rebuilds the journal; journalData is a view model for the TableView.
     */
    private static void rebuildJournalFromTransactions() {
        journalData.clear();
        DecimalFormat df = new DecimalFormat("#,##0.00");

        for (Transaction tx : Transaction.STORE) {
            String debitLabel = cleanAccountLabel(tx.getDebitAccount());
            String creditLabel = cleanAccountLabel(tx.getCreditAccount());

            String amtFormatted = FormatUtils.formatCurrency(tx.getAmount());
            journalData.add(new JournalEntry(tx.getDate().toString(), tx.getDescription(), debitLabel, amtFormatted, ""));
            journalData.add(new JournalEntry("", "", creditLabel, "", amtFormatted));

        }

        if (journalTable != null) journalTable.refresh();
    }

    private static String cleanAccountLabel(String raw) {
        if (raw == null) return "";
        return raw.replaceAll("\\s*\\[.*?\\]\\s*", "").trim();
    }

    /* ---------------------------- UTIL HELPERS ---------------------------- */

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

    /* ---------------------------- DATE PARSER ---------------------------- */

    /**
     * Attempts to parse a string with several common date patterns.
     * Returns null if none match.
     */
    private static LocalDate parseDate(String s) {
        if (s == null || s.trim().isEmpty()) return null;
        s = s.trim();

        try {
            return LocalDate.parse(s, DateTimeFormatter.ISO_LOCAL_DATE);
        } catch (DateTimeParseException ignored) { }

        DateTimeFormatter f1 = DateTimeFormatter.ofPattern("M/d/yyyy");
        try {
            return LocalDate.parse(s, f1);
        } catch (DateTimeParseException ignored) { }

        DateTimeFormatter f2 = DateTimeFormatter.ofPattern("M-d-yyyy");
        try {
            return LocalDate.parse(s, f2);
        } catch (DateTimeParseException ignored) { }

        DateTimeFormatter f3 = DateTimeFormatter.ofPattern("yyyy/M/d");
        try {
            return LocalDate.parse(s, f3);
        } catch (DateTimeParseException ignored) { }

        return null;
    }

    /* ---------------------------- MODEL ---------------------------- */

    /**
     * Optional helper used by NewTransactionScene to append a single journal entry row pair.
     * Keeps same display formatting as rebuildJournalFromTransactions().
     */
    public static void addJournalEntry(String date, String description,
                                       String debitAccount, double debitAmount,
                                       String creditAccount, double creditAmount) {
        DecimalFormat df = new DecimalFormat("#,##0.00");

        String cleanDebit = cleanAccountLabel(debitAccount);
        String cleanCredit = cleanAccountLabel(creditAccount);

        journalData.add(new JournalEntry(date, description, cleanDebit, df.format(debitAmount), ""));
        journalData.add(new JournalEntry("", "", cleanCredit, "", df.format(creditAmount)));
    }

    public static class JournalEntry {
        private final javafx.beans.property.SimpleStringProperty date;
        private final javafx.beans.property.SimpleStringProperty description;
        private final javafx.beans.property.SimpleStringProperty account;
        private final javafx.beans.property.SimpleStringProperty debit;
        private final javafx.beans.property.SimpleStringProperty credit;

        public JournalEntry(String date, String description, String account, String debit, String credit) {
            this.date = new javafx.beans.property.SimpleStringProperty(date);
            this.description = new javafx.beans.property.SimpleStringProperty(description);
            this.account = new javafx.beans.property.SimpleStringProperty(account);
            this.debit = new javafx.beans.property.SimpleStringProperty(debit);
            this.credit = new javafx.beans.property.SimpleStringProperty(credit);
        }

        public javafx.beans.property.StringProperty dateProperty() { return date; }
        public javafx.beans.property.StringProperty descriptionProperty() { return description; }
        public javafx.beans.property.StringProperty accountProperty() { return account; }
        public javafx.beans.property.StringProperty debitProperty() { return debit; }
        public javafx.beans.property.StringProperty creditProperty() { return credit; }
    }
}
