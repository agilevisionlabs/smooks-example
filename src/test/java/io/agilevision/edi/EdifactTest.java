package io.agilevision.edi;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class EdifactTest {

    static String resource(String name) throws IOException {
        try (InputStream in = EdifactTest.class.getResourceAsStream("/" + name)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    /** Smooks ends each segment with CR LF; the fixtures use LF. */
    static String lf(String edi) {
        return edi.replace("\r\n", "\n");
    }

    @Test
    void readsOrders() throws IOException {
        String xml = Edifact.toXml(resource("orders.edi"));

        assertEquals("ORDERS", Xml.value(xml, "//UNH/S009/E0065"));
        assertEquals("PO-4711", Xml.value(xml, "//BGM/E1004"));
        assertEquals(List.of("4006381333931", "4006381333948"), Xml.values(xml, "//LIN/C212/E7140"));
        assertEquals(List.of("48", "12"), Xml.values(xml, "//QTY/C186/E6060"));
    }

    @Test
    void writesWhatItReads() throws IOException {
        String edifact = resource("orders.edi");

        assertEquals(edifact, lf(Edifact.toEdifact(Edifact.toXml(edifact))));
    }

    @Test
    void writesPurchaseOrderAsOrders() throws IOException {
        Envelope envelope = new Envelope("BUYER", "SUPPLIER", 1, LocalDateTime.of(2026, 12, 5, 10, 30));

        String orders = Edifact.orders(OrderExchange.sampleOrder(), envelope);

        // The fixture is the same order, with a UNA service string advice and another reference.
        String expected = resource("orders.edi").replace("UNA:+.? '\n", "").replace("ORD0001", "1");
        assertEquals(expected, lf(orders));
    }

    @Test
    void readsAcknowledgement() {
        String contrl = "UNB+UNOC:3+SUPPLIER:ZZ+BUYER:ZZ+261205:1030+1'UNH+1+CONTRL:D:96A:UN'"
                + "UCI+ORD0001+BUYER:ZZ+SUPPLIER:ZZ+7'UNT+3+1'UNZ+1+1'";

        assertEquals("  interchange ORD0001: action 7", OrderExchange.describeEdifact(Edifact.toXml(contrl)));
    }
}
