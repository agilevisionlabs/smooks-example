package io.agilevision.edi;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Exchanges orders with the simulated suppliers in vendredi/workspace. Runs when VENDREDI_URL
 * is set, as it is for the app service in compose.yaml: {@code docker compose run --rm app}.
 */
@EnabledIfEnvironmentVariable(named = "VENDREDI_URL", matches = ".+")
class VendrediExchangeTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(10);

    private static ReplyInbox inbox;
    private final Vendredi vendredi = Vendredi.fromEnvironment();

    @BeforeAll
    static void listen() throws IOException {
        inbox = ReplyInbox.listen(OrderExchange.REPLY_PORT);
    }

    @AfterAll
    static void stop() {
        inbox.close();
    }

    @Test
    void edifactSupplierAcknowledgesAndConfirmsOrders() throws Exception {
        Envelope envelope = Envelope.now("BUYER", "SUPPLIER");
        vendredi.sendEdifact("/edifact/orders", Edifact.orders(OrderExchange.sampleOrder(), envelope));

        Map<String, String> replies = byType(inbox.take(2, TIMEOUT), Edifact::toXml, "//UNH/S009/E0065");

        String contrl = replies.get("CONTRL");
        assertEquals(String.valueOf(envelope.controlNumber()), Xml.value(contrl, "//UCI/E0020"));
        assertEquals("7", Xml.value(contrl, "//UCI/E0083"));          // 7: interchange accepted

        String ordrsp = replies.get("ORDRSP");
        assertEquals("PO-4711", Xml.value(ordrsp, "//BGM/E1004"));
        assertEquals("29", Xml.value(ordrsp, "//BGM/E1225"));         // 29: accepted without amendment
        assertEquals(List.of("4006381333931", "4006381333948"), Xml.values(ordrsp, "//LIN/C212/E7140"));
        assertEquals(List.of("48", "12"), Xml.values(ordrsp, "//QTY/C186/E6060"));
    }

    @Test
    void x12SupplierAcknowledgesAndConfirmsPurchaseOrders() throws Exception {
        Envelope envelope = Envelope.now("BUYER", "SUPPLIER");
        vendredi.sendX12("/x12/850", X12.purchaseOrder(OrderExchange.sampleOrder(), envelope));

        Map<String, String> replies = byType(inbox.take(2, TIMEOUT), X12::toXml, "//ST/ST01");

        String ack = replies.get("997");
        assertEquals(String.valueOf(envelope.controlNumber()), Xml.value(ack, "//AK1/AK102"));
        assertEquals("A", Xml.value(ack, "//AK5/AK501"));             // A: transaction set accepted
        assertEquals("A", Xml.value(ack, "//AK9/AK901"));             // A: group accepted

        String confirmation = replies.get("855");
        assertEquals("PO-4711", Xml.value(confirmation, "//BAK/BAK03"));
        assertEquals("AD", Xml.value(confirmation, "//BAK/BAK02"));   // AD: acknowledged with detail, no change
        assertEquals(List.of("IA", "IA"), Xml.values(confirmation, "//ACK/ACK01"));  // IA: item accepted
        assertEquals(List.of("48", "12"), Xml.values(confirmation, "//ACK/ACK02"));
    }

    /** The replies as XML, keyed by message type, since acknowledgement and reply may arrive in any order. */
    private static Map<String, String> byType(List<ReplyInbox.Reply> replies, Function<String, String> toXml,
                                              String typePath) {
        return replies.stream()
                .map(reply -> toXml.apply(reply.body()))
                .collect(Collectors.toMap(xml -> Xml.value(xml, typePath), Function.identity()));
    }
}
