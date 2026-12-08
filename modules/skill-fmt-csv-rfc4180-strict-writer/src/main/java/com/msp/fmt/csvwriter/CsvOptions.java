package com.msp.fmt.csvwriter;

import java.util.Objects;

/**
 * Configuration options for RFC 4180 CSV serialization.
 *
 * @param delimiter           field separator character (default {@code ','})
 * @param lineEnding          record terminator (default {@code "\r\n"} per RFC 4180)
 * @param neutralizeFormulas  when {@code true}, prefixes fields starting with {@code =}, {@code +},
 *                            {@code -}, {@code @}, {@code \t}, or {@code \r} with {@code '} to
 *                            neutralize spreadsheet formula injection
 * @param alwaysQuote         when {@code true}, wraps every field in double quotes
 */
public record CsvOptions(
        char delimiter,
        String lineEnding,
        boolean neutralizeFormulas,
        boolean alwaysQuote
) {
    public CsvOptions {
        if (delimiter == '"' || delimiter == '\r' || delimiter == '\n') {
            throw new IllegalArgumentException("Invalid CSV delimiter: " + delimiter);
        }
        Objects.requireNonNull(lineEnding, "lineEnding must not be null");
        if (lineEnding.isEmpty()) {
            throw new IllegalArgumentException("lineEnding must not be empty");
        }
    }

    public static CsvOptions rfc4180Safe() {
        return new CsvOptions(',', "\r\n", true, false);
    }

    public static CsvOptions rfc4180Raw() {
        return new CsvOptions(',', "\r\n", false, false);
    }
}
