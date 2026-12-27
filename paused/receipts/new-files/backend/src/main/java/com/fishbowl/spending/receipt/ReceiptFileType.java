package com.fishbowl.spending.receipt;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Optional;

/** The accepted uploads, recognized by their first bytes because a declared type can be wrong. */
public enum ReceiptFileType {
    JPEG("image/jpeg"),
    PNG("image/png"),
    WEBP("image/webp"),
    PDF("application/pdf");

    private final String contentType;

    ReceiptFileType(String contentType) {
        this.contentType = contentType;
    }

    public String contentType() {
        return contentType;
    }

    public static Optional<ReceiptFileType> detect(byte[] content) {
        return Arrays.stream(values()).filter(type -> type.matches(content)).findFirst();
    }

    private boolean matches(byte[] content) {
        return switch (this) {
            case JPEG -> hasAt(content, 0, "\u00FF\u00D8\u00FF");
            case PNG -> hasAt(content, 0, "\u0089PNG\r\n\u001A\n");
            case WEBP -> hasAt(content, 0, "RIFF") && hasAt(content, 8, "WEBP");
            case PDF -> hasAt(content, 0, "%PDF-");
        };
    }

    private static boolean hasAt(byte[] content, int offset, String signature) {
        byte[] expected = signature.getBytes(StandardCharsets.ISO_8859_1);
        int end = offset + expected.length;
        return content.length >= end && Arrays.equals(content, offset, end, expected, 0, expected.length);
    }
}
