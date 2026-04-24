package work.mxwilbur.economy.util;

import java.util.Locale;

public final class MoneyFormatter {
    private MoneyFormatter() {
    }

    public static String format(double amount) {
        if (amount == Math.rint(amount)) {
            return "$" + String.format(Locale.US, "%,.0f", amount);
        }
        return "$" + String.format(Locale.US, "%,.2f", amount);
    }

    public static String formatPlain(double amount) {
        if (amount == Math.rint(amount)) {
            return String.format(Locale.US, "%,.0f", amount);
        }
        return String.format(Locale.US, "%,.2f", amount);
    }
}

