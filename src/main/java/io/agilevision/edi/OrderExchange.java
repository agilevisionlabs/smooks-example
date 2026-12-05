package io.agilevision.edi;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;

/**
 * Sends one purchase order to each of Vendredi's simulated suppliers, first as EDIFACT ORDERS
 * and then as an X12 850, and prints the replies they send back.
 *
 * <p>Run it with {@code docker compose run --rm app mvn -q compile exec:java}.
 */
public final class OrderExchange {

    /** Where the Vendredi workspace posts replies: see send.url in vendredi/workspace/vendredi.toml. */
    public static final int REPLY_PORT = 8181;

    private static final Duration REPLY_TIMEOUT = Duration.ofSeconds(10);

    private OrderExchange() {
    }

    /** The purchase order this example sends. */
    public static PurchaseOrder sampleOrder() {
        return new PurchaseOrder("PO-4711", LocalDate.of(2026, 12, 5), LocalDate.of(2026, 12, 12),
                new PurchaseOrder.Party("5412345000013", "Buyer Inc"),
                new PurchaseOrder.Party("5412345000020", "Main Warehouse"),
                List.of(new PurchaseOrder.Line("4006381333931", "Widget, blue", 48, new BigDecimal("9.25")),
                        new PurchaseOrder.Line("4006381333948", "Widget, red", 12, new BigDecimal("24"))));
    }

    public static void main(String[] args) throws Exception {
        Vendredi vendredi = Vendredi.fromEnvironment();
        PurchaseOrder order = sampleOrder();
        try (ReplyInbox inbox = ReplyInbox.listen(REPLY_PORT)) {
            String orders = Edifact.orders(order, Envelope.now("BUYER", "SUPPLIER"));
            System.out.println("EDIFACT ORDERS sent to " + vendredi.base().resolve("/edifact/orders"));
            System.out.println(orders);
            vendredi.sendEdifact("/edifact/orders", orders);
            for (ReplyInbox.Reply reply : inbox.take(2, REPLY_TIMEOUT)) {
                String xml = Edifact.toXml(reply.body());
                System.out.println("Received " + Xml.value(xml, "//UNH/S009/E0065") + ":");
                System.out.println(reply.body());
                System.out.println(describeEdifact(xml));
            }

            String purchaseOrder = X12.purchaseOrder(order, Envelope.now("BUYER", "SUPPLIER"));
            System.out.println();
            System.out.println("X12 850 sent to " + vendredi.base().resolve("/x12/850"));
            System.out.println(purchaseOrder);
            vendredi.sendX12("/x12/850", purchaseOrder);
            for (ReplyInbox.Reply reply : inbox.take(2, REPLY_TIMEOUT)) {
                String xml = X12.toXml(reply.body());
                System.out.println("Received " + Xml.value(xml, "//ST/ST01") + ":");
                System.out.println(reply.body());
                System.out.println(describeX12(xml));
            }
        }
    }

    /** What an EDIFACT reply says, read from the XML Smooks made of it. */
    static String describeEdifact(String xml) {
        return switch (Xml.value(xml, "//UNH/S009/E0065")) {
            // UCI action code 7: the interchange was received and accepted. 4 would mean rejected.
            case "CONTRL" -> "  interchange %s: action %s".formatted(
                    Xml.value(xml, "//UCI/E0020"), Xml.value(xml, "//UCI/E0083"));
            // BGM response type 29: accepted without amendment. Each LIN repeats a line's GTIN.
            case "ORDRSP" -> "  order %s: response %s, lines %s".formatted(
                    Xml.value(xml, "//BGM/E1004"), Xml.value(xml, "//BGM/E1225"),
                    Xml.values(xml, "//LIN/C212/E7140"));
            case String other -> "  " + other;
        };
    }

    /** What an X12 reply says, read from the XML Smooks made of it. */
    static String describeX12(String xml) {
        return switch (Xml.value(xml, "//ST/ST01")) {
            // AK9 A: the functional group was accepted. AK5 does the same for each transaction set.
            case "997" -> "  group %s: %s, transaction sets accepted %s of %s".formatted(
                    Xml.value(xml, "//AK1/AK102"), Xml.value(xml, "//AK9/AK901"),
                    Xml.value(xml, "//AK9/AK904"), Xml.value(xml, "//AK9/AK902"));
            // BAK02 AD: acknowledged with detail, no change. Each ACK IA: item accepted.
            case "855" -> "  order %s: %s, line statuses %s".formatted(
                    Xml.value(xml, "//BAK/BAK03"), Xml.value(xml, "//BAK/BAK02"),
                    Xml.values(xml, "//ACK/ACK01"));
            case String other -> "  " + other;
        };
    }
}
