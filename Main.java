import javafx.application.Application;
import javafx.stage.Stage;

/**
 * Main application launcher for the Accounting System.
 * - This class extends JavaFX Application, meaning it becomes the entry point
 *   for any JavaFX program.
 * - The overridden start() method is automatically called after JavaFX initializes.
 * - Sets the title of the window.
 * - Loads the first UI screen to (NewTransactionScene).
 * - Displays the main program window.
 */
public class Main extends Application {

    @Override
    public void start(Stage primaryStage) {
        // Set the window title
        primaryStage.setTitle("Accounting System");

        /**
         * Loads the first scene of the system.
         * NewTransactionScene.create() returns a fully built Scene object.
         *
         * Technical note:
         * - Scenes are containers that hold UI layouts.
         * - Stages are the windows.
         * - We attach a Scene to a Stage to display it.
         */
        primaryStage.setScene(NewTransactionScene.create(primaryStage));

        // Display the window to the user
        primaryStage.show();
    }

    /**
     * Entry point for the Java application.
     *
     * Technical note:
     * - launch(args) internally prepares JavaFX runtime
     *   then calls the start() method automatically.
     */
    public static void main(String[] args) {
        launch(args);  // Starts JavaFX engine
    }
}
