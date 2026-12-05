package io.agilevision.edi;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * A purchase order as the buyer's application holds it, independent of any EDI standard.
 * {@link Edifact} writes it as an ORDERS message and {@link X12} as an 850 transaction set.
 */
public record PurchaseOrder(String number, LocalDate orderDate, LocalDate deliveryDate,
                            Party buyer, Party shipTo, List<Line> lines) {

    /** A company or location, identified by its GLN (Global Location Number). */
    public record Party(String gln, String name) {
    }

    /** An ordered item, identified by its GTIN (the barcode number). */
    public record Line(String gtin, String description, int quantity, BigDecimal unitPrice) {
    }
}
