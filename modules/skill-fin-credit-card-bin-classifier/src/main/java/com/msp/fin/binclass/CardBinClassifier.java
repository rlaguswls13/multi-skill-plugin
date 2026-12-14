package com.msp.fin.binclass;

import java.util.Objects;

/**
 * Classifies payment card PANs/BINs by IIN prefix into card networks
 * (VISA, MASTERCARD, AMEX, JCB, DISCOVER, UNIONPAY, DINERS) and validates Luhn checksums.
 */
public final class CardBinClassifier {

    public enum CardNetwork { VISA, MASTERCARD, AMEX, JCB, DISCOVER, UNIONPAY, DINERS, UNKNOWN }

    public record BinInfo(CardNetwork network, String bin6, int length, boolean luhnValid) {}

    private CardBinClassifier() {}

    public static BinInfo classify(String panOrBin) {
        Objects.requireNonNull(panOrBin, "panOrBin");
        String digits = panOrBin.replaceAll("[\\s-]+", "");
        if (digits.length() < 6 || !digits.matches("\\d+")) {
            throw new IllegalArgumentException("Card number/BIN must contain at least 6 digits");
        }
        String bin6 = digits.substring(0, 6);
        int p2 = Integer.parseInt(digits.substring(0, 2));
        int p4 = Integer.parseInt(digits.substring(0, 4));
        int p6 = Integer.parseInt(bin6);

        CardNetwork net;
        if (digits.startsWith("4")) {
            net = CardNetwork.VISA;
        } else if ((p2 >= 51 && p2 <= 55) || (p4 >= 2221 && p4 <= 2720)) {
            net = CardNetwork.MASTERCARD;
        } else if (p2 == 34 || p2 == 37) {
            net = CardNetwork.AMEX;
        } else if (p4 >= 3528 && p4 <= 3589) {
            net = CardNetwork.JCB;
        } else if (digits.startsWith("62")) {
            net = CardNetwork.UNIONPAY;
        } else if (digits.startsWith("6011") || digits.startsWith("65")
                || (p6 >= 622126 && p6 <= 622925) || (p4 >= 6440 && p4 <= 6499)) {
            net = CardNetwork.DISCOVER;
        } else if (p2 == 36 || p2 == 38 || (p4 >= 3000 && p4 <= 3059)) {
            net = CardNetwork.DINERS;
        } else {
            net = CardNetwork.UNKNOWN;
        }

        boolean luhn = digits.length() >= 12 && isLuhnValid(digits);
        return new BinInfo(net, bin6, digits.length(), luhn);
    }

    public static boolean isLuhnValid(String digits) {
        int sum = 0;
        boolean dbl = false;
        for (int i = digits.length() - 1; i >= 0; i--) {
            int d = digits.charAt(i) - '0';
            if (d < 0 || d > 9) return false;
            if (dbl) {
                d *= 2;
                if (d > 9) d -= 9;
            }
            sum += d;
            dbl = !dbl;
        }
        return sum % 10 == 0;
    }
}
