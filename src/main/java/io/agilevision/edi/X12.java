package io.agilevision.edi;

import io.agilevision.edi.Xml.Element;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static io.agilevision.edi.Xml.el;

/**
 * ANSI X12 with the Smooks EDI cartridge and the DFDL schema in {@code x12/x12-5010.dfdl.xsd}.
 * X12 implementation guides are licensed, so unlike EDIFACT there is no schema pack to depend on:
 * the schema describes the segments this example exchanges.
 */
public final class X12 {

    private static final Translator PARSER = new Translator("x12/parse.xml");
    private static final Translator UNPARSER = new Translator("x12/unparse.xml");
    private static final DateTimeFormatter CCYYMMDD = DateTimeFormatter.BASIC_ISO_DATE;

    private X12() {
    }

    /** X12 to XML. */
    public static String toXml(String x12) {
        return PARSER.translate(x12);
    }

    /** XML to X12. */
    public static String toX12(String xml) {
        return UNPARSER.translate(xml);
    }

    /** The purchase order as an 850 transaction set in its own interchange. */
    public static String purchaseOrder(PurchaseOrder order, Envelope envelope) {
        return toX12(Xml.render(purchaseOrderXml(order, envelope), Map.of()));
    }

    /** The XML that Smooks writes as an 850: one element per segment and element, named by position. */
    public static Element purchaseOrderXml(PurchaseOrder order, Envelope envelope) {
        List<Element> body = new ArrayList<>();
        body.add(el("BEG",
                el("BEG01", "00"),                            // 00: original
                el("BEG02", "SA"),                            // SA: stand-alone order
                el("BEG03", order.number()),
                el("BEG05", order.orderDate().format(CCYYMMDD))));  // BEG04, the release number, is omitted
        body.add(el("DTM", el("DTM01", "002"), el("DTM02", order.deliveryDate().format(CCYYMMDD))));  // 002: delivery requested
        body.add(party("BY", order.buyer()));
        body.add(party("ST", order.shipTo()));                // ST: ship to
        for (int i = 0; i < order.lines().size(); i++) {
            PurchaseOrder.Line line = order.lines().get(i);
            body.add(el("PO1Loop",
                    el("PO1",
                            el("PO101", String.valueOf(i + 1)),
                            el("PO102", String.valueOf(line.quantity())),
                            el("PO103", "EA"),                // EA: each
                            el("PO104", line.unitPrice().toPlainString()),
                            el("PO106", "EN"),                // EN: EAN/GTIN-13
                            el("PO107", line.gtin())),
                    el("PID", el("PID01", "F"), el("PID05", line.description()))));  // F: free-form
        }
        body.add(el("CTT", el("CTT01", String.valueOf(order.lines().size()))));

        // SE01 counts the segments from ST to SE: ST, BEG, DTM, two N1, two per line (PO1, PID), CTT and SE.
        int segments = 7 + 2 * order.lines().size();
        String control = String.format("%09d", envelope.controlNumber());
        String group = String.valueOf(envelope.controlNumber());
        return el("Interchange",
                el("ISA",
                        el("ISA01", "00"), el("ISA02", " ".repeat(10)),           // no authorization information
                        el("ISA03", "00"), el("ISA04", " ".repeat(10)),           // no security information
                        el("ISA05", Envelope.QUALIFIER), el("ISA06", pad(envelope.sender())),
                        el("ISA07", Envelope.QUALIFIER), el("ISA08", pad(envelope.receiver())),
                        el("ISA09", envelope.created().format(DateTimeFormatter.ofPattern("yyMMdd"))),
                        el("ISA10", envelope.created().format(DateTimeFormatter.ofPattern("HHmm"))),
                        el("ISA11", "^"),                     // repetition separator
                        el("ISA12", "00501"),
                        el("ISA13", control),
                        el("ISA14", "0"),                     // no TA1 interchange acknowledgment requested
                        el("ISA15", "T"),                     // T: test data, P: production
                        el("ISA16", ":")),                    // component separator
                el("FunctionalGroup",
                        el("GS",
                                el("GS01", "PO"),             // PO: purchase orders
                                el("GS02", envelope.sender()),
                                el("GS03", envelope.receiver()),
                                el("GS04", envelope.created().format(CCYYMMDD)),
                                el("GS05", envelope.created().format(DateTimeFormatter.ofPattern("HHmm"))),
                                el("GS06", group),
                                el("GS07", "X"),              // X: ASC X12
                                el("GS08", "005010")),
                        el("TransactionSet",
                                el("ST", el("ST01", "850"), el("ST02", "0001")),
                                el("PurchaseOrder", body),
                                el("SE", el("SE01", String.valueOf(segments)), el("SE02", "0001"))),
                        el("GE", el("GE01", "1"), el("GE02", group))),
                el("IEA", el("IEA01", "1"), el("IEA02", control)));
    }

    private static Element party(String role, PurchaseOrder.Party party) {
        return el("N1Loop", el("N1",
                el("N101", role),
                el("N102", party.name()),
                el("N103", "UL"),                             // UL: GLN
                el("N104", party.gln())));
    }

    /** ISA IDs are fixed width: 15 characters, padded with spaces. */
    private static String pad(String id) {
        return String.format("%-15s", id);
    }
}
