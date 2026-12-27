package com.fishbowl.spending.transaction;

/** How a transaction entered the system. RECEIPT is reserved for receipt uploads. */
public enum TransactionSource {
    MANUAL,
    RECEIPT
}
