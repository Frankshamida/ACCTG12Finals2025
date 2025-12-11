import java.text.DecimalFormat;

/**
 * Small formatting utilities used across scenes.
 */
public class FormatUtils {

    // DecimalFormat for positive numbers (we'll handle negative manually)
    private static final DecimalFormat DF = new DecimalFormat("#,##0.00");

    /**
     * Format a currency value with commas and two decimals.
     * If value is negative, returns parentheses-style: (1,234.00)
     * If value is zero or positive, returns normal: 1,234.00
     *
     * Examples:
     *  formatCurrency(1234.5)  -> "1,234.50"
     *  formatCurrency(-1234.5) -> "(1,234.50)"
     */
    public static String formatCurrency(double value) {
        if (Double.isNaN(value)) return "0.00";
        if (value < 0) {
            return "(" + DF.format(Math.abs(value)) + ")";
        } else {
            return DF.format(value);
        }
    }
}
