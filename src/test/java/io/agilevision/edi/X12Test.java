package io.agilevision.edi;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;

import static io.agilevision.edi.EdifactTest.lf;
import static io.agilevision.edi.EdifactTest.resource;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class X12Test {

    @Test
    void readsPurchaseOrder() throws IOException {
        String xml = X12.toXml(resource("purchase-order.x12"));

        assertEquals("850", Xml.value(xml, "//ST/ST01"));
        assertEquals("PO-4711", Xml.value(xml, "//BEG/BEG03"));
        assertEquals(List.of("48", "12"), Xml.values(xml, "//PO1/PO102"));
        assertEquals(List.of("Widget, blue", "Widget, red"), Xml.values(xml, "//PID/PID05"));
    }

    @Test
    void writesWhatItReads() throws IOException {
        String x12 = resource("purchase-order.x12");

        assertEquals(x12, lf(X12.toX12(X12.toXml(x12))));
    }

    @Test
    void writesPurchaseOrderAs850() throws IOException {
        Envelope envelope = new Envelope("BUYER", "SUPPLIER", 1, LocalDateTime.of(2026, 12, 5, 10, 30));

        String x12 = X12.purchaseOrder(OrderExchange.sampleOrder(), envelope);

        assertEquals(resource("purchase-order.x12"), lf(x12));
    }

    @Test
    void readsAcknowledgements() {
        String ack = "ISA*00*          *00*          *ZZ*SUPPLIER       *ZZ*BUYER          *261205*1030*^*00501*000000001*0*T*:~"
                + "GS*FA*SUPPLIER*BUYER*20261205*1030*1*X*005010~ST*997*0001~AK1*PO*1*005010~AK2*850*0001~AK5*A~"
                + "AK9*A*1*1*1~SE*6*0001~GE*1*1~IEA*1*000000001~";

        assertEquals("  group 1: A, transaction sets accepted 1 of 1", OrderExchange.describeX12(X12.toXml(ack)));
    }

    @Test
    void rejectsShortIsaElement() {
        // ISA elements are fixed width; validation catches a sender ID that is not padded to 15.
        String broken = "ISA*00*          *00*          *ZZ*BUYER*ZZ*SUPPLIER       *261205*1030*^*00501*000000001*0*T*:~"
                + "GS*FA*SUPPLIER*BUYER*20261205*1030*1*X*005010~ST*997*0001~AK1*PO*1~AK9*A*1*1*1~SE*4*0001~"
                + "GE*1*1~IEA*1*000000001~";

        assertThrows(RuntimeException.class, () -> X12.toXml(broken));
    }
}
