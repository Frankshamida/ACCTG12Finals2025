import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.scene.control.Alert.AlertType;
import java.io.*;
import java.text.DecimalFormat;
import java.time.LocalDate;

/**
 * NewTransactionScene.java
 *
 * Responsibility:
 *  - Provides the UI to create a new financial transaction (date, description, debit, credit, amount).
 *  - Validates input, formats amount, posts transaction to the in-memory store,
 *    updates account balances, and writes an entry to the General Journal.
 *  - Supports loading transactions from CSV and saving current transactions to CSV (simple CSV I/O).
 *
 * Technical notes:
 *  - This class builds a JavaFX Scene (Stage -> Scene -> Nodes).
 *  - Uses DatePicker for date input; supports pressing ENTER in the editor to parse.
 *  - Uses ComboBox populated with account entries (string labels "Name [TYPE]").
 *  - Transactions are stored via Transaction.addTransaction(...) which updates ObservableList in Transaction.STORE.
 *  - Account balances are updated by iterating Account.getAccounts() and calling applyTransaction(amount, isDebit).
 *  - CSV methods use simple comma-splitting (beware commas in descriptions); we skip lines with invalid formats.
 *
 * Related files (dependencies & important methods/variables used):
 *  - Transaction.java
 *      • Transaction(LocalDate, String, String, String, double)
 *      • static ObservableList<Transaction> STORE
 *      • static void addTransaction(Transaction t)
 *      • getters: getDate(), getDescription(), getDebitAccount(), getCreditAccount(), getAmount()
 *
 *  - Account.java
 *      • static ObservableList<Account> getAccounts()
 *      • void applyTransaction(double amount, boolean isDebit)
 *      • getters: getName(), getType(), getBalance()
 *
 *  - AccountsScene.java
 *      • static void recalcAccountBalances()   <-- invoked here after posting a transaction to refresh account views
 *
 *  - GeneralJournalScene.java
 *      • static void addJournalEntry(String date, String description, String debitAccount, double debitAmount,
 *                                     String creditAccount, double creditAmount)
 *
 *  - AccountingData.java (optional / recommended)
 *      • static LocalDate parseDate(String) - if you want flexible CSV date parsing (used by other scenes)
 *
 * Important caution:
 *  - CSV parsing here uses `String.split(",")`. If a description contains commas, parsing will break.
 *    For production use, switch to a proper CSV parser (OpenCSV or manual parsing with quoted fields).
 */
public class NewTransactionScene {

    public static Scene create(Stage stage) {

        // ----- Sidebar + Header (navigation) -----
        VBox sidebar = buildSidebar(stage);
        HBox header = buildHeader(stage);

        // ----- Form container styling -----
        VBox formBox = new VBox(10);
        formBox.setPadding(new Insets(28));
        formBox.setAlignment(Pos.TOP_LEFT);
        formBox.setStyle("""
                -fx-background-color: white;
                -fx-border-color: #b5b5b5;
                -fx-border-radius: 10;
                -fx-background-radius: 10;
                """);

        // Title
        Label titleLabel = new Label("➕ New Transaction");
        titleLabel.setFont(Font.font("Arial", FontWeight.BOLD, 26));
        titleLabel.setTextFill(Color.web("#2f5d32"));

        // ----- Form fields -----

        // Date field (DatePicker with quick-enter parsing)
        Label dateLabel = new Label("Date");
        DatePicker datePicker = new DatePicker(LocalDate.now());
        datePicker.setPromptText("e.g. MM/DD/YYYY");
        // Allow pressing Enter in the editor to parse typed date
        datePicker.getEditor().setOnKeyPressed(ev -> {
            if (ev.getCode() == KeyCode.ENTER) {
                datePicker.setValue(datePicker.getConverter().fromString(datePicker.getEditor().getText()));
            }
        });

        // Description
        Label descLabel = new Label("Description");
        TextField descField = new TextField();
        descField.setPromptText("Enter description");

        // Debit & Credit account combo boxes (populated from fixed list)
        Label debitLabel = new Label("Debit Account");
        ComboBox<String> debitBox = new ComboBox<>();
        fillAccountList(debitBox);

        Label creditLabel = new Label("Credit Account");
        ComboBox<String> creditBox = new ComboBox<>();
        fillAccountList(creditBox);

        // Amount field (text) - formatting applied on successful add
        Label amountLabel = new Label("Amount");
        TextField amountField = new TextField();
        amountField.setPromptText("e.g. 10000 or 10,000");

        // ----- Action buttons (ADD / CLEAR) -----
        HBox actionBtns = new HBox(15);
        actionBtns.setAlignment(Pos.CENTER);
        // small layout tweak — you had a left padding; keep it but it can be adjusted
        actionBtns.setPadding(new Insets(0, 320, 0, 0));

        Button addBtn = new Button("ADD");
        Button clearBtn = new Button("CLEAR");

        // Button styles (hover effects are duplicated for enter/exit)
        addBtn.setStyle("-fx-background-color: #4a8f4f; -fx-text-fill: white; -fx-font-weight: bold; -fx-font-size: 14px; -fx-padding: 10 20;");
        clearBtn.setStyle("-fx-background-color: #d32f2f; -fx-text-fill: white; -fx-font-weight: bold; -fx-font-size: 14px; -fx-padding: 10 15;");

        addBtn.setOnMouseEntered(e -> addBtn.setStyle("-fx-background-color: #66bb6a; -fx-text-fill: white; -fx-font-weight: bold; -fx-font-size: 14px; -fx-padding: 10 20;"));
        addBtn.setOnMouseExited(e -> addBtn.setStyle("-fx-background-color: #4a8f4f; -fx-text-fill: white; -fx-font-weight: bold; -fx-font-size: 14px; -fx-padding: 10 20;"));
        clearBtn.setOnMouseEntered(e -> clearBtn.setStyle("-fx-background-color: #ef5350; -fx-text-fill: white; -fx-font-weight: bold; -fx-font-size: 14px; -fx-padding: 10 15;"));
        clearBtn.setOnMouseExited(e -> clearBtn.setStyle("-fx-background-color: #d32f2f; -fx-text-fill: white; -fx-font-weight: bold; -fx-font-size: 14px; -fx-padding: 10 15;"));

        Label statusLabel = new Label();            // used to show messages (error/success)
        statusLabel.setFont(Font.font("Arial", 13));
        statusLabel.setVisible(false);

        actionBtns.getChildren().addAll(addBtn, clearBtn);

        // ----- ADD button behavior (core posting logic) -----
        addBtn.setOnAction(e -> {
            // Read and validate form
            String desc = descField.getText().trim();
            String debit = debitBox.getValue();
            String credit = creditBox.getValue();
            String amtText = amountField.getText().replace(",", "").trim();

            if (desc.isEmpty() || debit == null || credit == null || amtText.isEmpty() || datePicker.getValue() == null) {
                showStatus(statusLabel, "Please complete all fields!", Color.RED);
                return;
            }

            try {
                // Parse numeric amount
                double amount = Double.parseDouble(amtText);

                // Format amount in the field to currency-like string
                amountField.setText(FormatUtils.formatCurrency(amount));

                // Create Transaction object and add to central store
                Transaction t = new Transaction(datePicker.getValue(), desc, debit, credit, amount);
                Transaction.addTransaction(t);

                // Update Account balances (search by account name ignoring the [TYPE] suffix)
                String cleanDebit = debit.replaceAll("\\s*\\[.*?\\]\\s*", "").trim();
                String cleanCredit = credit.replaceAll("\\s*\\[.*?\\]\\s*", "").trim();

                for (Account acc : Account.getAccounts()) {
                    if (acc.getName().equalsIgnoreCase(cleanDebit)) {
                        // Debit the selected debit account
                        acc.applyTransaction(amount, true);
                    }
                    if (acc.getName().equalsIgnoreCase(cleanCredit)) {
                        // Credit the selected credit account
                        acc.applyTransaction(amount, false);
                    }
                }

                // Notify AccountsScene to recalculate and refresh any account displays
                // (AccountsScene.recalcAccountBalances should update UI components reading Account.getAccounts())
                AccountsScene.recalcAccountBalances();

                // Add a general journal entry (two lines: debit then credit)
                GeneralJournalScene.addJournalEntry(
                        datePicker.getValue().toString(),
                        desc,
                        debit, amount,
                        credit, amount
                );

                // Success feedback
                showStatus(statusLabel, "Transaction added successfully!", Color.GREEN);

            } catch (NumberFormatException ex) {
                // Amount parse error
                showStatus(statusLabel, "Invalid amount!", Color.RED);
            }
        });

        // ----- CLEAR button resets form to defaults -----
        clearBtn.setOnAction(e -> {
            datePicker.setValue(LocalDate.now());
            descField.clear();
            debitBox.setValue(null);
            creditBox.setValue(null);
            amountField.clear();
            statusLabel.setVisible(false);
        });

        // ----- Layout (Grid) for form fields -----
        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(10);
        grid.setPadding(new Insets(10, 0, 10, 0));
        grid.add(dateLabel, 0, 0);
        grid.add(datePicker, 1, 0);
        grid.add(descLabel, 0, 1);
        grid.add(descField, 1, 1);
        grid.add(debitLabel, 0, 2);
        grid.add(debitBox, 1, 2);
        grid.add(creditLabel, 0, 3);
        grid.add(creditBox, 1, 3);
        grid.add(amountLabel, 0, 4);
        grid.add(amountField, 1, 4);

        ColumnConstraints c0 = new ColumnConstraints();
        c0.setPercentWidth(25);
        ColumnConstraints c1 = new ColumnConstraints();
        c1.setPercentWidth(75);
        grid.getColumnConstraints().addAll(c0, c1);

        formBox.getChildren().addAll(titleLabel, grid, actionBtns, statusLabel);

        // ----- Main border layout for scene -----
        BorderPane root = new BorderPane();
        root.setLeft(sidebar);
        root.setTop(header);
        root.setCenter(formBox);
        BorderPane.setMargin(formBox, new Insets(30));

        double width = (stage.getScene() != null) ? stage.getScene().getWidth() : 900;
        double height = (stage.getScene() != null) ? stage.getScene().getHeight() : 600;
        boolean wasMaximized = stage.isMaximized();

        Scene scene = new Scene(root, width, height);
        stage.setScene(scene);
        stage.setMaximized(wasMaximized);
        stage.show();

        return scene;
    }

    /* ---------------------------- CSV LOGIC ---------------------------- */
    /**
     * Load CSV and append transactions into the current in-memory Transaction.STORE.
     * Note: the implementation performs a simple split(",") — it will fail for descriptions with commas.
     * Consider using a CSV parser for more robust behavior.
     */
    public static void loadCSV(Stage stage) {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Open Transactions CSV");
        fileChooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV Files", "*.csv"));
        File file = fileChooser.showOpenDialog(stage);
        if (file == null) return;

        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            reader.readLine(); // Skip header if present
            String line;
            int added = 0;
            while ((line = reader.readLine()) != null) {
                String[] parts = line.split(",");
                if (parts.length == 5) {
                    // Optional: Delegating date parsing to AccountingData for multiple formats
                    LocalDate date = AccountingData.parseDate(parts[0].trim());
                    if (date == null) continue; // skip invalid date lines

                    String desc = parts[1].trim();
                    String debit = parts[2].trim();
                    String credit = parts[3].trim();
                    double amount = Double.parseDouble(parts[4].trim());

                    Transaction.addTransaction(new Transaction(date, desc, debit, credit, amount));
                    added++;
                }
            }
            showInfo("CSV Loaded", added + " new transactions added successfully!");
        } catch (Exception ex) {
            showError("Error loading CSV", ex.getMessage());
        }
    }

    /**
     * Save all transactions (Transaction.STORE) to a CSV file.
     * Writes header + each transaction line.
     */
    private static void saveCSV(Stage stage) {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Save Transactions CSV");
        fileChooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV Files", "*.csv"));
        File file = fileChooser.showSaveDialog(stage);
        if (file == null) return;

        try (BufferedWriter writer = new BufferedWriter(new FileWriter(file))) {
            writer.write("Date,Description,Debit,Credit,Amount");
            writer.newLine();
            for (Transaction tx : Transaction.STORE) {
                writer.write(tx.getDate() + "," +
                        tx.getDescription() + "," +
                        tx.getDebitAccount() + "," +
                        tx.getCreditAccount() + "," +
                        tx.getAmount());
                writer.newLine();
            }
            showInfo("CSV Saved", "All transactions have been saved successfully!");
        } catch (IOException e) {
            showError("Error saving CSV", e.getMessage());
        }
    }

    /* ---------------------------- UTIL HELPERS ---------------------------- */

    private static void showInfo(String title, String msg) {
        Alert a = new Alert(AlertType.INFORMATION);
        a.setTitle(title);
        a.setHeaderText(null);
        a.setContentText(msg);
        a.showAndWait();
    }

    private static void showError(String title, String msg) {
        Alert a = new Alert(AlertType.ERROR);
        a.setTitle(title);
        a.setHeaderText(null);
        a.setContentText(msg);
        a.showAndWait();
    }

    /* ---------------------------- UI HELPERS ---------------------------- */

    /**
     * Build the left navigation sidebar and hook up navigation actions.
     * Each button switches scenes by calling the other scene's create(stage) method.
     */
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

        btnNew.setOnAction(e -> stage.setScene(NewTransactionScene.create(stage)));
        btnTransactions.setOnAction(e -> stage.setScene(TransactionsScene.create(stage)));
        btnAccounts.setOnAction(e -> stage.setScene(AccountsScene.create(stage)));
        btnJournal.setOnAction(e -> stage.setScene(GeneralJournalScene.create(stage)));
        btnLedger.setOnAction(e -> stage.setScene(GeneralLedgerScene.create(stage)));
        btnBalance.setOnAction(e -> stage.setScene(BalanceSheetScene.create(stage)));

        sidebar.getChildren().addAll(buttons);
        return sidebar;
    }

    /**
     * Builds the top header bar (title + small utility buttons).
     * The Load and Save buttons are wired to the CSV methods above.
     */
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

        Button btnLoad = new Button("📂 Load CSV");
        Button btnSave = new Button("💾 Save CSV");
        Button btnAbout = new Button("❓ About");

        Button[] buttons = {btnLoad, btnSave, btnAbout};
        for (Button b : buttons) {
            b.setFont(Font.font("Arial", FontWeight.BOLD, 13));
            b.setStyle("-fx-background-color: white; -fx-text-fill: #2f5d32; -fx-background-radius: 10;");
            b.setOnMouseEntered(e -> b.setStyle("-fx-background-color: #c8e6c9; -fx-text-fill: #2f5d32; -fx-background-radius: 10;"));
            b.setOnMouseExited(e -> b.setStyle("-fx-background-color: white; -fx-text-fill: #2f5d32; -fx-background-radius: 10;"));
        }

        // Wire CSV actions
        btnLoad.setOnAction(e -> loadCSV(stage));
        btnSave.setOnAction(e -> saveCSV(stage));

        //About pop up
        btnAbout.setOnAction(e -> {
            Alert about = new Alert(AlertType.INFORMATION);
            about.setTitle("About This System");
            about.setHeaderText("📘 Accounting System");
            about.setContentText("""
                    This system was developed for educational purposes.\n
                    It helps users record and manage financial transactions easily, reduces errors, and provides a clear view of financial records.

                    👥 Team Members:
                    - Ave Marie Abos
                    - Hazel Mae Calvo
                    - Jean Mariel Enseñales
                    - Frank Dweezel Gomez
                    - Francis Justin Ingalls
                    - Joshua Miguel Lerio
                    - Jerrylyn Mae Montejo
                    - Justine Jake Ruelan
                    - Eides Jun Sapugay
                    - Laurence Vergara
                    """);
            about.showAndWait();
        });

        HBox rightButtons = new HBox(10, btnLoad, btnSave, btnAbout);
        rightButtons.setAlignment(Pos.CENTER_RIGHT);

        header.getChildren().addAll(titleBox, spacer, rightButtons);
        return header;
    }

    /**
     * Fill the account ComboBox with display labels "Name [TYPE]".
     * Note: this source is a static, fixed set here — could be replaced with Account.getAccounts() list.
     */
    private static void fillAccountList(ComboBox<String> comboBox) {
        comboBox.getItems().addAll(
                "Cash [ASSET]",
                "Accounts Receivable [ASSET]",
                "Prepaid Expenses [ASSET]",
                "Equipment [ASSET]",
                "Inventory [ASSET]",
                "Accounts Payable [LIABILITY]",
                "Notes Payable [LIABILITY]",
                "Owner's Capital [EQUITY]",
                "Sales Revenue [INCOME]",
                "Service Revenue [INCOME]",
                "Cost of Goods [EXPENSE]",
                "Rent Expense [EXPENSE]",
                "Salaries Expense [EXPENSE]",
                "Utilities Expense [EXPENSE]"
        );
        comboBox.setPromptText("Select account");
    }

    /**
     * Set status label visible and colored for quick feedback (errors or success).
     */
    private static void showStatus(Label label, String message, Color color) {
        label.setTextFill(color);
        label.setText(message);
        label.setVisible(true);
    }
}
