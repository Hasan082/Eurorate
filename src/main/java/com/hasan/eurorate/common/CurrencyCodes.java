package com.hasan.eurorate.common;

import java.util.Locale;
import java.util.regex.Pattern;

public final class CurrencyCodes {

    private static final Pattern CODE = Pattern.compile("[A-Z]{3}");

    private CurrencyCodes() {
    }

    public static String normalize(String currency) {
        if (currency == null) {
            throw new IllegalArgumentException("Currency cannot be null");
        }
        String code = currency.trim().toUpperCase(Locale.ROOT);
        if (!CODE.matcher(code).matches()) {
            throw new IllegalArgumentException("Invalid currency code");
        }
        return code;
    }
}