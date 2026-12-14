package com.msp.fmt.vcard;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Pure Java 21 RFC 6350 vCard 4.0 encoder and decoder supporting line unfolding,
 * {@code FN}, {@code ORG}, {@code EMAIL}, {@code TEL}, and arbitrary extension properties.
 */
public final class VCardRfc6350Codec {

    public record VCard(String fullName, String organization, List<String> emails, List<String> phones,
                        Map<String, String> extras) {
        public VCard {
            Objects.requireNonNull(fullName, "fullName");
            emails = List.copyOf(emails);
            phones = List.copyOf(phones);
            extras = Map.copyOf(extras);
        }
    }

    private VCardRfc6350Codec() {}

    public static String encode(VCard card) {
        Objects.requireNonNull(card, "card");
        StringBuilder sb = new StringBuilder();
        sb.append("BEGIN:VCARD\r\n");
        sb.append("VERSION:4.0\r\n");
        sb.append("FN:").append(escape(card.fullName())).append("\r\n");
        if (card.organization() != null && !card.organization().isBlank()) {
            sb.append("ORG:").append(escape(card.organization())).append("\r\n");
        }
        for (String email : card.emails()) sb.append("EMAIL:").append(email).append("\r\n");
        for (String phone : card.phones()) sb.append("TEL:").append(phone).append("\r\n");
        for (Map.Entry<String, String> e : card.extras().entrySet()) {
            sb.append(e.getKey().toUpperCase()).append(':').append(escape(e.getValue())).append("\r\n");
        }
        sb.append("END:VCARD\r\n");
        return sb.toString();
    }

    public static VCard decode(String vcardText) {
        Objects.requireNonNull(vcardText, "vcardText");
        String unfolded = vcardText.replaceAll("\\r?\\n[ \\t]", "");
        String[] lines = unfolded.split("\\r?\\n");
        String fn = null;
        String org = null;
        List<String> emails = new ArrayList<>();
        List<String> phones = new ArrayList<>();
        Map<String, String> extras = new LinkedHashMap<>();
        boolean inCard = false;

        for (String line : lines) {
            if (line.equalsIgnoreCase("BEGIN:VCARD")) { inCard = true; continue; }
            if (line.equalsIgnoreCase("END:VCARD")) break;
            if (!inCard) continue;
            int colon = line.indexOf(':');
            if (colon <= 0) continue;
            String propPart = line.substring(0, colon);
            int semi = propPart.indexOf(';');
            String propName = (semi >= 0 ? propPart.substring(0, semi) : propPart).trim().toUpperCase();
            String value = unescape(line.substring(colon + 1).trim());
            switch (propName) {
                case "VERSION" -> {}
                case "FN" -> fn = value;
                case "ORG" -> org = value;
                case "EMAIL" -> emails.add(value);
                case "TEL" -> phones.add(value);
                default -> extras.put(propName, value);
            }
        }
        if (fn == null) throw new IllegalArgumentException("Missing required FN property in vCard");
        return new VCard(fn, org, emails, phones, extras);
    }

    private static String escape(String s) {
        return s.replace("\\", "\\\\").replace(",", "\\,").replace(";", "\\;").replace("\n", "\\n");
    }

    private static String unescape(String s) {
        return s.replace("\\n", "\n").replace("\\;", ";").replace("\\,", ",").replace("\\\\", "\\");
    }
}
