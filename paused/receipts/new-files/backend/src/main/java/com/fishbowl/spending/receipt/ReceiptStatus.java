package com.fishbowl.spending.receipt;

public enum ReceiptStatus {
    /** Read, and waiting for the user to review it. */
    READ,
    /** Kept, but the user has to type in the details. */
    UNREADABLE,
    /** Reviewed and saved as a transaction. */
    SAVED
}
