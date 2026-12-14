package com.msp.fin.krbank;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Korean KFTC 3-digit bank &amp; financial institution code registry with Korean/English names and SWIFT/BIC lookup (Pure Java 21).
 */
public final class KoreanBankCodeRegistry {

    public record BankInfo(String code, String koreanName, String englishName, String swiftBic, boolean internetBank) {
    }

    private static final Map<String, BankInfo> BY_CODE = new LinkedHashMap<>();

    static {
        register("002", "산업은행", "Korea Development Bank", "KODBKRSE", false);
        register("003", "기업은행", "Industrial Bank of Korea", "IBKOKRSE", false);
        register("004", "국민은행", "KB Kookmin Bank", "CZNBKRSE", false);
        register("007", "수협은행", "Suhyup Bank", "NFFCKRSE", false);
        register("011", "농협은행", "NH NongHyup Bank", "NACFKRSE", false);
        register("020", "우리은행", "Woori Bank", "HVBKKRSE", false);
        register("023", "SC제일은행", "Standard Chartered Korea", "SCBLKRSE", false);
        register("027", "한국씨티은행", "Citibank Korea", "CITIKRSX", false);
        register("031", "아이엠뱅크", "iM Bank", "DAEBKR22", false);
        register("032", "부산은행", "Busan Bank", "PUSBKR2P", false);
        register("034", "광주은행", "Kwangju Bank", "KWABKRSE", false);
        register("035", "제주은행", "Jeju Bank", "JJBKKR22", false);
        register("037", "전북은행", "Jeonbuk Bank", "JEONKRSE", false);
        register("039", "경남은행", "Kyongnam Bank", "KYNAKR22", false);
        register("045", "새마을금고", "MG Community Credit Cooperatives", "KFSBKRSE", false);
        register("048", "신협", "National Credit Union Federation of Korea", "NACUKRSE", false);
        register("071", "우체국", "Korea Post", "SHBKKRSE", false);
        register("081", "하나은행", "Hana Bank", "KOEXKRSE", false);
        register("088", "신한은행", "Shinhan Bank", "SHBKKRSE", false);
        register("089", "케이뱅크", "K Bank", "KBANKRSE", true);
        register("090", "카카오뱅크", "KakaoBank", "KAKOKR22", true);
        register("092", "토스뱅크", "Toss Bank", "TOSSKRSE", true);
    }

    private static void register(String code, String ko, String en, String bic, boolean internet) {
        BY_CODE.put(code, new BankInfo(code, ko, en, bic, internet));
    }

    private KoreanBankCodeRegistry() {
    }

    public static Optional<BankInfo> findByCode(String code) {
        if (code == null) return Optional.empty();
        String trimmed = code.trim();
        if (trimmed.length() == 2) trimmed = "0" + trimmed;
        return Optional.ofNullable(BY_CODE.get(trimmed));
    }

    public static boolean isValidCode(String code) {
        return findByCode(code).isPresent();
    }

    public static Optional<BankInfo> findByName(String nameQuery) {
        Objects.requireNonNull(nameQuery, "nameQuery");
        String q = nameQuery.trim().toLowerCase();
        for (BankInfo b : BY_CODE.values()) {
            if (b.koreanName().toLowerCase().contains(q) || b.englishName().toLowerCase().contains(q)) {
                return Optional.of(b);
            }
        }
        return Optional.empty();
    }

    public static List<BankInfo> internetBanks() {
        return BY_CODE.values().stream().filter(BankInfo::internetBank).toList();
    }

    public static List<BankInfo> allBanks() {
        return List.copyOf(BY_CODE.values());
    }
}
