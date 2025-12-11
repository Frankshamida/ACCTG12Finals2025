import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.print.PrinterJob;
import javafx.scene.Node;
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
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * BalanceSheetScene.java
 *
 * Purpose / Functionality:
 * - Displays a two-column Balance Sheet UI: Assets on the left, Liabilities & Equity (plus
 *   Income/Expense summarized as Net Income) on the right.
 * - Allows loading transactions from a CSV file (append mode) and saving current transactions to CSV.
 * - Provides a "Print Balance Sheet" button centered under the two tables that builds a
 *   print-optimized node and sends it to the default printer using JavaFX PrinterJob.
 * - Keeps totals bolded and highlights totals row visually.
 *
 * NOTE: Uses FormatUtils.formatCurrency(...) for consistent currency formatting (parentheses for negatives).
 */
public class BalanceSheetScene {

    /**
     * Build and return the Balance Sheet scene.
     */
    public static Scene create(Stage stage) {
        VBox sidebar = buildSidebar(stage);
        HeaderButtons header = buildHeader(stage);

        Label title = new Label("⚖ Balance Sheet");
        title.setFont(Font.font("Arial", FontWeight.BOLD, 28));
        title.setTextFill(Color.web("#2f5d32"));

        // ===== LEFT TABLE (Assets) =====
        TableView<AccountEntry> assetsTable = new TableView<>();
        assetsTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        assetsTable.setPrefHeight(400);
        assetsTable.setPrefWidth(400);

        TableColumn<AccountEntry, String> assetNameCol = new TableColumn<>("Asset");
        assetNameCol.setCellValueFactory(cell -> cell.getValue().nameProperty());

        TableColumn<AccountEntry, String> assetAmtCol = new TableColumn<>("Amount");
        assetAmtCol.setCellValueFactory(cell -> cell.getValue().amountProperty());
        assetAmtCol.setStyle("-fx-alignment: CENTER-RIGHT;");

        assetsTable.getColumns().addAll(assetNameCol, assetAmtCol);

        // ===== RIGHT TABLE (Liabilities & Equity + Income/Expense) =====
        TableView<AccountEntry> liabilitiesTable = new TableView<>();
        liabilitiesTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        liabilitiesTable.setPrefHeight(400);
        liabilitiesTable.setPrefWidth(400);

        TableColumn<AccountEntry, String> liabNameCol = new TableColumn<>("Liabilities & Equity");
        liabNameCol.setCellValueFactory(cell -> cell.getValue().nameProperty());

        TableColumn<AccountEntry, String> liabAmtCol = new TableColumn<>("Amount");
        liabAmtCol.setCellValueFactory(cell -> cell.getValue().amountProperty());
        liabAmtCol.setStyle("-fx-alignment: CENTER-RIGHT;");

        liabilitiesTable.getColumns().addAll(liabNameCol, liabAmtCol);

        // ===== Populate Data =====
        updateTables(assetsTable, liabilitiesTable);

        // Make totals bold and highlight them
        applyBoldRowStyle(assetsTable);
        applyBoldRowStyle(liabilitiesTable);

        // ===== Center Layout =====
        HBox tablesBox = new HBox(30, assetsTable, liabilitiesTable);
        tablesBox.setAlignment(Pos.CENTER);
        HBox.setHgrow(assetsTable, Priority.ALWAYS);
        HBox.setHgrow(liabilitiesTable, Priority.ALWAYS);

        // ===== Print button centered under tables =====
        Button btnPrint = new Button("🖨 Print Balance Sheet");
        btnPrint.setFont(Font.font("Arial", FontWeight.BOLD, 14));
        btnPrint.setPrefHeight(35);
        btnPrint.setPrefWidth(190);

        // Rounded green button with hover effect
        btnPrint.setStyle(
                "-fx-background-color: linear-gradient(#4CAF50, #2E7D32);" + "-fx-text-fill: white;" +
                "-fx-background-radius: 22;" + "-fx-border-radius: 22;" +
                "-fx-padding: 8 18;" + "-fx-cursor: hand;" +
                "-fx-font-weight: bold;"
        );

        btnPrint.setOnMouseEntered(e -> {
            btnPrint.setStyle(
                    "-fx-background-color: linear-gradient(#66BB6A, #4CAF50);" + "-fx-text-fill: white;" +
                    "-fx-background-radius: 22;" + "-fx-border-radius: 22;" +
                    "-fx-padding: 8 18;" + "-fx-cursor: hand;" +
                    "-fx-font-weight: bold;"
            );
            btnPrint.setScaleX(1.03);
            btnPrint.setScaleY(1.03);
        });

        btnPrint.setOnMouseExited(e -> {
            btnPrint.setStyle(
                    "-fx-background-color: linear-gradient(#4CAF50, #2E7D32);" + "-fx-text-fill: white;" +
                    "-fx-background-radius: 22;" + "-fx-border-radius: 22;" +
                    "-fx-padding: 8 18;" +  "-fx-cursor: hand;" +
                    "-fx-font-weight: bold;"
            );
            btnPrint.setScaleX(1.0);
            btnPrint.setScaleY(1.0);
        });

        // When clicked, build a printable node and invoke the print routine
        btnPrint.setOnAction(e -> {
            Node printable = buildPrintableBalanceSheetNode();
            printNode(stage, printable);
        });

        HBox printBox = new HBox(btnPrint);
        printBox.setAlignment(Pos.CENTER);
        printBox.setPadding(new Insets(10, 0, 0, 0));

        VBox centerBox = new VBox(12, title, tablesBox, printBox);
        centerBox.setPadding(new Insets(30));
        centerBox.setAlignment(Pos.TOP_CENTER);
        centerBox.setStyle("-fx-background-color: white; -fx-border-color: #b5b5b5; -fx-border-radius: 10; -fx-background-radius: 10;");
        VBox.setVgrow(tablesBox, Priority.ALWAYS);

        // ===== Root Layout =====
        BorderPane root = new BorderPane();
        root.setLeft(sidebar);
        root.setTop(header.header);
        root.setCenter(centerBox);
        BorderPane.setMargin(centerBox, new Insets(30));

        double width = stage.getScene() == null ? 1000 : stage.getScene().getWidth();
        double height = stage.getScene() == null ? 600 : stage.getScene().getHeight();
        Scene scene = new Scene(root, width, height);
        scene.getRoot().setStyle("-fx-background-color: #f4f4f4;");

        boolean wasMaximized = stage.isMaximized();
        stage.setScene(scene);
        stage.setMaximized(wasMaximized);
        stage.show();

        // ===== CSV Actions wired to header buttons =====
        header.btnLoad.setOnAction(e -> loadCSV(stage, assetsTable, liabilitiesTable));
        header.btnSave.setOnAction(e -> saveCSV(stage));

        return scene;
    }

    /**
     * Rebuilds the left/right table items from Account.getAccounts().
     * Includes Income & Expense adjustment into Liabilities & Equity via Net Income line.
     */
    private static void updateTables(TableView<AccountEntry> assetsTable, TableView<AccountEntry> liabilitiesTable) {
        ObservableList<AccountEntry> assets = FXCollections.observableArrayList();
        ObservableList<AccountEntry> liabilities = FXCollections.observableArrayList();

        double totalAssets = 0;
        double totalLiabEq = 0;

        double totalIncome = 0;
        double totalExpense = 0;

        // Iterate accounts and categorize them
        for (Account a : Account.getAccounts()) {
            double bal = a.getBalance();
            if (Math.abs(bal) < 0.005) continue; // skip near-zero balances

            switch (a.getType().toUpperCase()) {
                case "ASSET":
                    assets.add(new AccountEntry(a.getName(), FormatUtils.formatCurrency(bal), false));
                    totalAssets += bal;
                    break;

                case "LIABILITY":
                case "EQUITY":
                    liabilities.add(new AccountEntry(a.getName(), FormatUtils.formatCurrency(bal), false));
                    totalLiabEq += bal;
                    break;

                case "INCOME":
                    // Income increases equity - show on right side (positive amounts)
                    liabilities.add(new AccountEntry(a.getName(), FormatUtils.formatCurrency(bal), false));
                    totalIncome += bal;
                    break;

                case "EXPENSE":
                    // Expenses reduce equity - present as negative (parentheses) by negating when formatting
                    liabilities.add(new AccountEntry(a.getName(), FormatUtils.formatCurrency(-bal), false));
                    totalExpense += bal;
                    break;

                default:
                    // Unknown account type - skip or extend behavior here
                    break;
            }
        }

        // Calculate net income and include it in Liabilities & Equity totals (affects equity)
        double netIncome = totalIncome - totalExpense;
        if (Math.abs(netIncome) > 0.005) {
            liabilities.add(new AccountEntry("Net Income", FormatUtils.formatCurrency(netIncome), false));
            totalLiabEq += netIncome;
        }

        // Add totals with bold flag
        assets.add(new AccountEntry("Total Assets", FormatUtils.formatCurrency(totalAssets), true));
        liabilities.add(new AccountEntry("Total Liabilities & Equity", FormatUtils.formatCurrency(totalLiabEq), true));

        // Apply to table views
        assetsTable.setItems(assets);
        liabilitiesTable.setItems(liabilities);
    }

    /**
     * CSV loader: appends transactions to Transaction.STORE and updates the balance sheet tables.
     * CSV expected format: Date,Description,Debit,Credit,Amount
     */
    private static void loadCSV(Stage stage, TableView<AccountEntry> assetsTable, TableView<AccountEntry> liabilitiesTable) {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Open Transactions CSV");
        fileChooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV Files", "*.csv"));
        File file = fileChooser.showOpenDialog(stage);
        if (file == null) return;

        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line;
            reader.readLine(); // attempt to skip header (if present)

            int added = 0;
            while ((line = reader.readLine()) != null) {
                String[] parts = line.split(",", -1);
                if (parts.length >= 5) {
                    LocalDate date = AccountingData.parseDate(parts[0].trim());
                    if (date == null) continue;
                    String desc = parts[1].trim();
                    String debit = parts[2].trim();
                    String credit = parts[3].trim();
                    double amount;
                    try {
                        amount = Double.parseDouble(parts[4].trim().replaceAll(",", ""));
                    } catch (NumberFormatException nfe) {
                        continue;
                    }

                    Transaction tx = new Transaction(date, desc, debit, credit, amount);
                    Transaction.addTransaction(tx);
                    added++;
                }
            }

            // After appending transactions, update account balances and the Tables UI
            AccountsScene.recalcAccountBalances(); // ensure account balances reflect new transactions
            updateTables(assetsTable, liabilitiesTable);

            showInfo("CSV Loaded", added + " new transactions have been added successfully!");
        } catch (Exception ex) {
            showError("Error loading CSV", ex.getMessage());
        }
    }

    /**
     * Save current Transaction.STORE to CSV (export).
     */
    private static void saveCSV(Stage stage) {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Save Transactions CSV");
        fileChooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV Files", "*.csv"));
        File file = fileChooser.showSaveDialog(stage);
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
            showInfo("CSV Saved", "Transactions exported successfully!");
        } catch (IOException e) {
            showError("Error saving CSV", e.getMessage());
        }
    }

    // ===== Print helpers =====

    /**
     * Build a print-friendly node of the balance sheet (two columns + totals).
     * The returned Node is simple (VBox/HBox + Labels) so it prints cleanly.
     */
    private static Node buildPrintableBalanceSheetNode() {
        VBox root = new VBox(8);
        root.setPadding(new Insets(20));
        root.setPrefWidth(800);

        Label h1 = new Label("Accounting System");
        h1.setFont(Font.font("Arial", FontWeight.BOLD, 18));
        Label h2 = new Label("Balance Sheet");
        h2.setFont(Font.font("Arial", FontWeight.BOLD, 16));
        Label date = new Label("As of " + LocalDate.now().format(DateTimeFormatter.ofPattern("MMMM d, yyyy")));
        date.setFont(Font.font("Arial", 12));

        VBox headerTexts = new VBox(2, h1, h2, date);
        root.getChildren().addAll(headerTexts, new Separator());

        // Build left (assets) and right (liabilities & equity) columns
        VBox leftCol = new VBox(4);
        leftCol.getChildren().add(new Label("ASSETS"));
        double totalAssets = 0;

        VBox rightCol = new VBox(4);
        rightCol.getChildren().add(new Label("LIABILITIES & EQUITY"));
        double totalLiabEq = 0;
        double totalIncome = 0;
        double totalExpense = 0;

        for (Account a : Account.getAccounts()) {
            double bal = a.getBalance();
            if (Math.abs(bal) < 0.005) continue;

            String type = a.getType().toUpperCase();
            switch (type) {
                case "ASSET":
                    leftCol.getChildren().add(new Label(String.format("%-40s %12s", a.getName(), FormatUtils.formatCurrency(bal))));
                    totalAssets += bal;
                    break;
                case "LIABILITY":
                case "EQUITY":
                    rightCol.getChildren().add(new Label(String.format("%-40s %12s", a.getName(), FormatUtils.formatCurrency(bal))));
                    totalLiabEq += bal;
                    break;
                case "INCOME":
                    rightCol.getChildren().add(new Label(String.format("%-40s %12s", a.getName(), FormatUtils.formatCurrency(bal))));
                    totalIncome += bal;
                    break;
                case "EXPENSE":
                    rightCol.getChildren().add(new Label(String.format("%-40s %12s", a.getName(), FormatUtils.formatCurrency(-bal))));
                    totalExpense += bal;
                    break;
                default:
                    // ignore unknown types
                    break;
            }
        }

        // Add Net Income (Income - Expense) to the right column and totals
        double netIncome = totalIncome - totalExpense;
        if (Math.abs(netIncome) > 0.005) {
            rightCol.getChildren().add(new Separator());
            Label net = new Label(String.format("%-40s %12s", "Net Income", FormatUtils.formatCurrency(netIncome)));
            net.setFont(Font.font("Arial", FontWeight.BOLD, 12));
            rightCol.getChildren().add(net);
            totalLiabEq += netIncome;
        }

        // Totals
        leftCol.getChildren().add(new Separator());
        Label totalAssetsLabel = new Label("Total Assets: " + FormatUtils.formatCurrency(totalAssets));
        totalAssetsLabel.setFont(Font.font("Arial", FontWeight.BOLD, 12));
        leftCol.getChildren().add(totalAssetsLabel);

        rightCol.getChildren().add(new Separator());
        Label totalRight = new Label("Total Liabilities & Equity: " + FormatUtils.formatCurrency(totalLiabEq));
        totalRight.setFont(Font.font("Arial", FontWeight.BOLD, 12));
        rightCol.getChildren().add(totalRight);

        HBox cols = new HBox(60, leftCol, rightCol);
        cols.setPadding(new Insets(10, 0, 10, 0));
        root.getChildren().add(cols);

        root.getChildren().add(new Separator());
        Label footer = new Label("Printed by: Accounting System");
        footer.setFont(Font.font("Arial", 10));
        root.getChildren().add(footer);

        return root;
    }

    /**
     * Print the supplied node using JavaFX PrinterJob (shows print dialog).
     * Scales the node to the printable page width to avoid clipping.
     */
    private static void printNode(Stage stage, Node node) {
        PrinterJob job = PrinterJob.createPrinterJob();
        if (job == null) return;
        boolean proceed = job.showPrintDialog(stage);
        if (!proceed) return;

        // Scale node to page width if necessary
        double pageWidth = job.getJobSettings().getPageLayout().getPrintableWidth();
        double nodeWidth = node.prefWidth(-1);
        if (nodeWidth <= 0) nodeWidth = 800;
        double scale = Math.min(1.0, pageWidth / nodeWidth);
        node.getTransforms().add(new javafx.scene.transform.Scale(scale, scale));

        boolean printed = job.printPage(node);
        if (printed) job.endJob();

        // clear transforms after printing
        node.getTransforms().clear();
    }

    // ===== Helpers =====

    /**
     * Apply a row factory that highlights rows which are 'total' rows by styling them bold with a subtle background.
     */
    private static void applyBoldRowStyle(TableView<AccountEntry> table) {
        table.setRowFactory(tv -> new TableRow<>() {
            @Override
            protected void updateItem(AccountEntry item, boolean empty) {
                super.updateItem(item, empty);
                if (item == null || empty) {
                    setStyle("");
                } else if (item.isTotal()) {
                    setStyle("-fx-font-weight: bold; -fx-background-color: #e8f5e9;");
                } else {
                    setStyle("");
                }
            }
        });
    }

    /**
     * Build the left navigation sidebar (shared across scenes).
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
            b.setOnMouseEntered(ev -> b.setStyle("-fx-background-color: #dcedc8; -fx-background-radius: 16;"));
            b.setOnMouseExited(ev -> b.setStyle("-fx-background-color: white; -fx-background-radius: 16;"));
        }

        // Navigation actions (assumes other scenes exist)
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
     * Build header bar with Load / Save CSV and About buttons.
     * Returns a HeaderButtons container that includes the header and the actual Load/Save buttons
     * so the caller can wire actions if needed.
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
            b.setStyle("-fx-background-color: white; -fx-text-fill: #2f5d32; -fx-background-radius: 10; -fx-cursor: hand;");
            b.setOnMouseEntered(e -> b.setStyle("-fx-background-color: #c8e6c9; -fx-text-fill: #2f5d32; -fx-background-radius: 10; -fx-cursor: hand;"));
            b.setOnMouseExited(e -> b.setStyle("-fx-background-color: white; -fx-text-fill: #2f5d32; -fx-background-radius: 10; -fx-cursor: hand;"));
        }

        btnAbout.setOnAction(e -> {
            Alert aboutAlert = new Alert(Alert.AlertType.INFORMATION);
            aboutAlert.setTitle("About This System");
            aboutAlert.setHeaderText("📘 Accounting System");
            aboutAlert.setContentText(
                    "This system was developed for educational purposes.\n\n" +
                    "It helps users record and manage financial transactions easily, reduces errors, and provides a clear view of financial records.\n\n" +
                    "👥 Team Members:\n" +
                    "- Ave Marie Abos \n" +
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
            aboutAlert.showAndWait();
        });

        HBox buttonsBox = new HBox(10, btnLoad, btnSave, btnAbout);
        buttonsBox.setAlignment(Pos.CENTER_RIGHT);
        header.getChildren().addAll(titleBox, spacer, buttonsBox);

        return new HeaderButtons(header, btnLoad, btnSave);
    }

    /* ---------------------------- small utility helpers ---------------------------- */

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

    // HeaderButtons container so caller can wire load/save after create()
    private static class HeaderButtons {
        HBox header;
        Button btnLoad, btnSave;
        HeaderButtons(HBox h, Button l, Button s) { header = h; btnLoad = l; btnSave = s; }
    }

    // ===== AccountEntry model used by the TableView =====
    public static class AccountEntry {
        private final javafx.beans.property.SimpleStringProperty name;
        private final javafx.beans.property.SimpleStringProperty amount;
        private final boolean total;

        public AccountEntry(String name, String amount, boolean total) {
            this.name = new javafx.beans.property.SimpleStringProperty(name);
            this.amount = new javafx.beans.property.SimpleStringProperty(amount);
            this.total = total;
        }

        public javafx.beans.property.StringProperty nameProperty() { return name; }
        public javafx.beans.property.StringProperty amountProperty() { return amount; }
        public boolean isTotal() { return total; }
    }
}
