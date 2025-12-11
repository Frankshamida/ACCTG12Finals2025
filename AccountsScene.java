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
import javafx.collections.ObservableList;
import javafx.collections.FXCollections;
import java.text.DecimalFormat;
import java.time.LocalDate;
import java.io.*;

/**
 * AccountsScene.java
 *
 * UI scene that displays all accounts and their current balances.
 *
 * Responsibilities:
 *  - Show a table with Account Name, Type, and Balance.
 *  - Allow loading transactions from CSV (appends to Transaction.STORE).
 *  - Allow saving current transactions to CSV.
 *  - Recalculate account balances whenever transactions change.
 *
 * Connected files (dependencies):
 *  - Transaction.java      (Transaction.STORE, Transaction constructor, getters)
 *  - Account.java          (Account.getAccounts(), Account.applyTransaction(), getters/setters)
 *  - AccountingData.java   (AccountingData.parseDate(...) — used when parsing CSV dates)
 *  - NewTransactionScene.java, TransactionsScene.java, etc. — used for navigation only
 */
public class AccountsScene {

    /**
     * Build and return the Accounts scene.
     * @param stage the primary stage used for scene navigation and dialogs
     */
    public static Scene create(Stage stage) {
        // ----- Sidebar & Header -----
        VBox sidebar = buildSidebar(stage);
        HBox header = buildHeader(stage, stage); // owner used by FileChooser dialogs

        // ----- Table setup -----
        TableView<Account> table = new TableView<>();
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        table.setPrefHeight(450);

        // Column: Account Name
        TableColumn<Account, String> nameCol = new TableColumn<>("Account");
        nameCol.setCellValueFactory(cell ->
                new javafx.beans.property.SimpleStringProperty(cell.getValue().getName())
        );
        nameCol.setMinWidth(300);

        // Column: Account Type
        TableColumn<Account, String> typeCol = new TableColumn<>("Type");
        typeCol.setCellValueFactory(cell ->
                new javafx.beans.property.SimpleStringProperty(cell.getValue().getType())
        );
        typeCol.setMinWidth(200);

        // Column: Balance (formatted with parentheses for negatives)
        TableColumn<Account, String> balanceCol = new TableColumn<>("Balance");
        balanceCol.setCellValueFactory(cell ->
                new javafx.beans.property.SimpleStringProperty(
                        FormatUtils.formatCurrency(cell.getValue().getBalance())
                )
        );
        balanceCol.setMinWidth(200);
        balanceCol.setStyle("-fx-alignment: CENTER-LEFT;");

        table.getColumns().addAll(nameCol, typeCol, balanceCol);

        // Load account data (Account.getAccounts() returns an ObservableList<Account>)
        ObservableList<Account> data = Account.getAccounts();
        table.setItems(data);

        // Whenever Transaction.STORE changes (new CSV load or manual add),
        // recalcAccountBalances() is triggered and the table is refreshed.
        Transaction.STORE.addListener((javafx.collections.ListChangeListener<Transaction>) change -> {
            recalcAccountBalances();
            table.refresh();
        });

        // ----- Page Title and Layout -----
        Label title = new Label("💰 Accounts");
        title.setFont(Font.font("Arial", FontWeight.BOLD, 26));
        title.setTextFill(Color.web("#2f5d32"));

        VBox centerBox = new VBox(15, title, table);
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

        // Preserve previous window size / maximize state when switching scenes
        double width = (stage.getScene() != null) ? stage.getScene().getWidth() : 900;
        double height = (stage.getScene() != null) ? stage.getScene().getHeight() : 600;
        boolean wasMaximized = stage.isMaximized();

        Scene scene = new Scene(root, width, height);
        stage.setScene(scene);
        stage.setMaximized(wasMaximized);
        stage.show();

        // Initial balance calculation and table refresh
        recalcAccountBalances();
        table.refresh();

        return scene;
    }

    /* ==================== SIDEBAR ==================== */
    /**
     * Build the left navigation sidebar. Buttons navigate to other scenes.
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

        Button[] buttons = { btnNew, btnTransactions, btnAccounts, btnJournal, btnLedger, btnBalance };

        // Uniform styling and hover behavior
        for (Button b : buttons) {
            b.setMaxWidth(Double.MAX_VALUE);
            b.setPrefHeight(48);
            b.setFont(Font.font("Arial", FontWeight.BOLD, 15));
            b.setStyle("-fx-background-color: white; -fx-text-fill: black; -fx-background-radius: 16;");
            b.setOnMouseEntered(ev -> b.setStyle("-fx-background-color: #dcedc8; -fx-text-fill: black; -fx-background-radius: 16;"));
            b.setOnMouseExited(ev -> b.setStyle("-fx-background-color: white; -fx-text-fill: black; -fx-background-radius: 16;"));
        }

        // Navigation actions (assumes other scenes provide create(Stage))
        btnNew.setOnAction(e -> stage.setScene(NewTransactionScene.create(stage)));
        btnTransactions.setOnAction(e -> stage.setScene(TransactionsScene.create(stage)));
        btnAccounts.setOnAction(e -> stage.setScene(AccountsScene.create(stage)));
        btnJournal.setOnAction(e -> stage.setScene(GeneralJournalScene.create(stage)));
        btnLedger.setOnAction(e -> stage.setScene(GeneralLedgerScene.create(stage)));
        btnBalance.setOnAction(e -> stage.setScene(BalanceSheetScene.create(stage)));

        sidebar.getChildren().addAll(buttons);
        return sidebar;
    }

    /* ==================== HEADER ==================== */
    /**
     * Build the top header with Load/Save/About buttons.
     * The 'owner' Stage is used as the parent for file chooser dialogs.
     */
    private static HBox buildHeader(Stage stage, Stage owner) {
        HBox header = new HBox();
        header.setPadding(new Insets(15, 20, 15, 20));
        header.setStyle("-fx-background-color: #4a8f4f;");
        header.setAlignment(Pos.CENTER_LEFT);
        header.setSpacing(20);

        // Title block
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

        // Header Buttons
        Button btnLoad = new Button("📂 Load CSV");
        Button btnSave = new Button("💾 Save CSV");
        Button btnAbout = new Button("❓ About");

        Button[] headerButtons = { btnLoad, btnSave, btnAbout };
        for (Button b : headerButtons) {
            b.setFont(Font.font("Arial", FontWeight.BOLD, 13));
            b.setStyle("-fx-background-color: white; -fx-text-fill: #2f5d32; -fx-background-radius: 10;");
            b.setOnMouseEntered(e -> b.setStyle("-fx-background-color: #c8e6c9; -fx-text-fill: #2f5d32; -fx-background-radius: 10;"));
            b.setOnMouseExited(e -> b.setStyle("-fx-background-color: white; -fx-text-fill: #2f5d32; -fx-background-radius: 10;"));
        }

        // ===== Load CSV action =====
        btnLoad.setOnAction(e -> {
            FileChooser fileChooser = new FileChooser();
            fileChooser.setTitle("Open Transactions CSV");
            fileChooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV Files", "*.csv"));
            File file = fileChooser.showOpenDialog(owner);
            if (file == null) return;

            try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
                String line;
                int added = 0;
                reader.readLine(); // skip header
                while ((line = reader.readLine()) != null) {
                    String[] parts = line.split(",");
                    if (parts.length == 5) {
                        // Use AccountingData.parseDate to support multiple date formats
                        LocalDate date = AccountingData.parseDate(parts[0].trim());
                        if (date == null) continue; // skip invalid date formats

                        String desc = parts[1].trim();
                        String debit = parts[2].trim();
                        String credit = parts[3].trim();
                        double amount = Double.parseDouble(parts[4].trim());

                        // Append to global transaction store (keeps existing recent history)
                        Transaction.addTransaction(new Transaction(date, desc, debit, credit, amount));
                        added++;
                    }
                }
                // Recalculate balances for all accounts after adding transactions
                recalcAccountBalances();
                showInfo("CSV Loaded", added + " new transactions added successfully!");
            } catch (Exception ex) {
                showError("Error loading CSV", ex.getMessage());
            }
        });

        // ===== Save CSV action =====
        btnSave.setOnAction(e -> {
            FileChooser fileChooser = new FileChooser();
            fileChooser.setTitle("Save Transactions CSV");
            fileChooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV Files", "*.csv"));
            File file = fileChooser.showSaveDialog(owner);
            if (file == null) return;

            try (BufferedWriter writer = new BufferedWriter(new FileWriter(file))) {
                writer.write("Date,Description,Debit,Credit,Amount\n");
                for (Transaction tx : Transaction.STORE) {
                    writer.write(tx.getDate() + "," +
                            tx.getDescription() + "," +
                            tx.getDebitAccount() + "," +
                            tx.getCreditAccount() + "," +
                            tx.getAmount() + "\n");
                }
                showInfo("CSV Saved", "Transactions saved successfully!");
            } catch (Exception ex) {
                showError("Error saving CSV", ex.getMessage());
            }
        });

        // ===== About popup =====
        btnAbout.setOnAction(e -> {
            Alert alert = new Alert(Alert.AlertType.INFORMATION);
            alert.setTitle("About This System");
            alert.setHeaderText("📘 Accounting System");
            alert.setContentText("""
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
            alert.showAndWait();
        });

        HBox buttonBox = new HBox(10, btnLoad, btnSave, btnAbout);
        buttonBox.setAlignment(Pos.CENTER_RIGHT);

        header.getChildren().addAll(titleBox, spacer, buttonBox);
        return header;
    }

    /* ==================== ACCOUNT BALANCE LOGIC ==================== */
    /**
     * Recalculates the balances of all accounts by:
     *  - resetting account balances to 0
     *  - iterating through every transaction in Transaction.STORE (which is global)
     *  - applying the debit/credit to the matching Account using Account.applyTransaction()
     *
     * Important technical notes:
     *  - This approach recomputes balances from scratch (idempotent).
     *    It's simpler and avoids accumulation errors when transactions are reloaded.
     *  - Account.applyTransaction(amount, isDebit) contains the logic of whether the
     *    balance increases or decreases depending on the Account.type (ASSET, LIABILITY, etc.)
     */
    public static void recalcAccountBalances() {
        // Reset all balances first to avoid double-counting
        for (Account acc : Account.getAccounts()) {
            acc.setBalance(0);
        }

        // Apply every transaction in order to update balances
        for (Transaction tx : Transaction.STORE) {
            for (Account acc : Account.getAccounts()) {
                String cleanDebit = tx.getDebitAccount().replaceAll("\\s*\\[.*?\\]\\s*", "").trim();
                String cleanCredit = tx.getCreditAccount().replaceAll("\\s*\\[.*?\\]\\s*", "").trim();

                if (acc.getName().equalsIgnoreCase(cleanDebit)) {
                    acc.applyTransaction(tx.getAmount(), true);  // apply debit
                }
                if (acc.getName().equalsIgnoreCase(cleanCredit)) {
                    acc.applyTransaction(tx.getAmount(), false); // apply credit
                }
            }
        }
    }

    /* ==================== ALERT HELPERS ==================== */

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
}
