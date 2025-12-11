import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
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
import java.io.*;
import java.time.LocalDate;

/**
 * TransactionsScene.java
 *
 * UI scene that displays the list of transactions with search & sorting.
 *
 * Responsibilities:
 *  - Show transactions table (Date, Description, Debit, Credit, Amount).
 *  - Provide search/filter box (searches date, description, debit, credit, amount).
 *  - Allow loading transactions from a CSV (appends to Transaction.STORE).
 *  - Allow saving current transactions to a CSV file.
 *
 * Technical notes:
 *  - Uses Transaction.STORE (ObservableList<Transaction>) as the single source of truth.
 *    Table listens to that list via a FilteredList/SortedList wrapper.
 *  - CSV load **appends** to Transaction.STORE (keeps recent history). After appending,
 *    any listeners elsewhere (AccountsScene, BalanceSheetScene, etc.) should react if
 *    they observe Transaction.STORE.
 *  - Date parsing when loading CSV delegates to AccountingData.parseDate(...) which supports
 *    multiple formats. If parse fails, that line is skipped.
 *  - Simple CSV parsing uses String.split(",") — works for simple CSVs but fails if fields
 *    contain commas. For robust CSVs, use a CSV library (Apache Commons CSV).
 *
 * Connected files (dependencies):
 *  - Transaction.java        (Transaction.STORE, constructor, getters, getFormattedAmount())
 *  - AccountingData.java    (AccountingData.parseDate(...) for multiple date formats)
 *  - AccountsScene.java     (may listen to Transaction.STORE; recalc logic lives there)
 *  - BalanceSheetScene.java, GeneralJournalScene.java, etc. — navigation only
 */
public class TransactionsScene {

    public static Scene create(Stage stage) {
        // Sidebar and header (navigation)
        VBox sidebar = buildSidebar(stage);

        // Build header and get references to its load/save buttons
        HeaderButtons headerButtons = buildHeader(stage);

        // ===== Main content layout =====
        VBox centerBox = new VBox(16);
        centerBox.setPadding(new Insets(30));
        centerBox.setStyle("-fx-background-color: white;");
        centerBox.setAlignment(Pos.TOP_CENTER);

        Label title = new Label("📜 Transactions");
        title.setFont(Font.font("Arial", FontWeight.BOLD, 28));
        title.setTextFill(Color.web("#2f5d32"));

        // ===== Search field =====
        TextField searchField = new TextField();
        searchField.setPromptText("Search (date, description, debit, credit, amount)...");
        searchField.setMaxWidth(560);

        // ===== Table setup =====
        TableView<Transaction> table = new TableView<>();
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        VBox.setVgrow(table, Priority.ALWAYS);

        TableColumn<Transaction, String> dateCol = new TableColumn<>("Date");
        dateCol.setCellValueFactory(c ->
                new javafx.beans.property.SimpleStringProperty(c.getValue().getDate().toString()));
        dateCol.setMinWidth(120);

        TableColumn<Transaction, String> descCol = new TableColumn<>("Description");
        descCol.setCellValueFactory(c ->
                new javafx.beans.property.SimpleStringProperty(c.getValue().getDescription()));
        descCol.setMinWidth(220);

        TableColumn<Transaction, String> debitCol = new TableColumn<>("Debit Account");
        debitCol.setCellValueFactory(c ->
                new javafx.beans.property.SimpleStringProperty(c.getValue().getDebitAccount()));
        debitCol.setMinWidth(180);

        TableColumn<Transaction, String> creditCol = new TableColumn<>("Credit Account");
        creditCol.setCellValueFactory(c ->
                new javafx.beans.property.SimpleStringProperty(c.getValue().getCreditAccount()));
        creditCol.setMinWidth(180);

        TableColumn<Transaction, String> amountCol = new TableColumn<>("Amount");
        amountCol.setCellValueFactory(c ->
                new javafx.beans.property.SimpleStringProperty(c.getValue().getFormattedAmount()));
        amountCol.setStyle("-fx-alignment: CENTER-LEFT;");
        amountCol.setMinWidth(140);

        table.getColumns().addAll(dateCol, descCol, debitCol, creditCol, amountCol);

        // ===== Search + Filter implementation =====
        // Wrap the global Transaction.STORE so we can filter and sort without changing the store
        FilteredList<Transaction> filtered = new FilteredList<>(Transaction.STORE, p -> true);

        // Update predicate whenever user types
        searchField.textProperty().addListener((obs, oldV, newV) -> {
            String q = (newV == null) ? "" : newV.trim().toLowerCase();
            filtered.setPredicate(tx -> {
                if (q.isEmpty()) return true;

                // Check date (toString), description, debit, credit, formatted amount
                if (tx.getDate().toString().toLowerCase().contains(q)) return true;
                if (tx.getDescription() != null && tx.getDescription().toLowerCase().contains(q)) return true;
                if (tx.getDebitAccount() != null && tx.getDebitAccount().toLowerCase().contains(q)) return true;
                if (tx.getCreditAccount() != null && tx.getCreditAccount().toLowerCase().contains(q)) return true;
                if (tx.getFormattedAmount().toLowerCase().contains(q)) return true;

                // Also try matching raw numeric amount (approximate)
                try {
                    if (String.valueOf((long) tx.getAmount()).contains(q.replaceAll(",", ""))) return true;
                } catch (Exception ignored) { }
                return false;
            });
        });

        // Clear search quickly with ESC
        searchField.setOnKeyPressed(ev -> {
            if (ev.getCode() == KeyCode.ESCAPE) searchField.clear();
        });

        // SortedList wraps filtered list to allow table sorting if needed
        SortedList<Transaction> sorted = new SortedList<>(filtered);
        table.setItems(sorted);

        centerBox.getChildren().addAll(title, searchField, table);

        // ===== Root layout =====
        BorderPane root = new BorderPane();
        root.setLeft(sidebar);
        root.setTop(headerButtons.header);
        root.setCenter(centerBox);
        BorderPane.setMargin(centerBox, new Insets(20));

        double width = (stage.getScene() != null) ? stage.getScene().getWidth() : 900;
        double height = (stage.getScene() != null) ? stage.getScene().getHeight() : 600;
        boolean wasMaximized = stage.isMaximized();

        Scene scene = new Scene(root, width, height);
        stage.setScene(scene);
        stage.setMaximized(wasMaximized);
        stage.show();

        // Responsive table sizing
        scene.widthProperty().addListener((obs, oldW, newW) -> table.setPrefWidth(newW.doubleValue() - 100));
        scene.heightProperty().addListener((obs, oldH, newH) -> table.setPrefHeight(newH.doubleValue() - 200));

        // ===== CSV Actions (wired to header buttons) =====
        headerButtons.btnLoad.setOnAction(e -> loadCSV(stage, table));
        headerButtons.btnSave.setOnAction(e -> saveCSV(stage));

        return scene;
    }

    /* ---------------------------- CSV LOGIC ---------------------------- */

    /**
     * Loads transactions from a CSV file and appends them to Transaction.STORE.
     * CSV expected columns: Date,Description,Debit,Credit,Amount
     *
     * Important:
     *  - Appends (does not clear existing Transaction.STORE) to preserve recent history.
     *  - Delegates date parsing to AccountingData.parseDate(...) which tries multiple formats.
     */
    private static void loadCSV(Stage stage, TableView<Transaction> table) {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Open Transactions CSV");
        fileChooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV Files", "*.csv"));
        File file = fileChooser.showOpenDialog(stage);
        if (file == null) return;

        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line;
            int added = 0;

            // Optionally skip header row if present — this simply reads and ignores the first line.
            reader.readLine(); // skip header

            // Read each CSV line
            while ((line = reader.readLine()) != null) {
                String[] parts = line.split(",");
                if (parts.length == 5) {
                    // Use AccountingData.parseDate for robust parsing
                    LocalDate date = AccountingData.parseDate(parts[0].trim());
                    if (date == null) continue; // skip row with bad date

                    String desc = parts[1].trim();
                    String debit = parts[2].trim();
                    String credit = parts[3].trim();
                    double amount = Double.parseDouble(parts[4].trim());

                    // Add to global transaction store (newest-first behavior handled in Transaction.addTransaction)
                    Transaction.addTransaction(new Transaction(date, desc, debit, credit, amount));
                    added++;
                }
            }

            // Refresh table view (FilteredList/SortedList will reflect new data automatically)
            table.refresh();
            showInfo("CSV Loaded", added + " new transactions added successfully!");
        } catch (Exception ex) {
            showError("Error loading CSV", ex.getMessage());
        }
    }

    /**
     * Saves the current Transaction.STORE to a CSV file.
     * Format: Date,Description,Debit,Credit,Amount
     */
    private static void saveCSV(Stage stage) {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Save Transactions CSV");
        fileChooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV Files", "*.csv"));
        File file = fileChooser.showSaveDialog(stage);
        if (file == null) return;

        try (BufferedWriter writer = new BufferedWriter(new FileWriter(file))) {
            // Optional header
            writer.write("Date,Description,Debit,Credit,Amount");
            writer.newLine();

            for (Transaction tx : Transaction.STORE) {
                // Note: Using simple comma join. If fields can contain commas, switch to a proper CSV writer.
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

    /* ---------------------------- UI HELPERS ---------------------------- */

    /**
     * Build the left navigation sidebar.
     * Buttons navigate to other scenes; styling and hover behavior kept consistent.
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

        // Navigation actions (assumes other scenes exist with create(Stage))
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
     * Build header and return both header HBox and references to its load/save buttons.
     * The returned HeaderButtons object is used so caller can wire load/save actions.
     */
    private static HeaderButtons buildHeader(Stage stage) {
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

        Button[] topButtons = {btnLoad, btnSave, btnAbout};
        for (Button b : topButtons) {
            b.setFont(Font.font("Arial", FontWeight.BOLD, 13));
            b.setStyle("-fx-background-color: white; -fx-text-fill: #2f5d32; -fx-background-radius: 10;");
            b.setOnMouseEntered(ev -> b.setStyle("-fx-background-color: #c8e6c9; -fx-text-fill: #2f5d32; -fx-background-radius: 10;"));
            b.setOnMouseExited(ev -> b.setStyle("-fx-background-color: white; -fx-text-fill: #2f5d32; -fx-background-radius: 10;"));
        }

        // About dialog
        btnAbout.setOnAction(e -> {
            Alert about = new Alert(Alert.AlertType.INFORMATION);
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

        HBox buttonBox = new HBox(10, btnLoad, btnSave, btnAbout);
        buttonBox.setAlignment(Pos.CENTER_RIGHT);

        header.getChildren().addAll(titleBox, spacer, buttonBox);

        return new HeaderButtons(header, btnLoad, btnSave);
    }

    // Simple holder to return header + its key buttons for wiring
    private static class HeaderButtons {
        HBox header;
        Button btnLoad, btnSave;
        HeaderButtons(HBox h, Button l, Button s) {
            this.header = h;
            this.btnLoad = l;
            this.btnSave = s;
        }
    }
}
