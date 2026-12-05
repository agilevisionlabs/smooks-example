package io.agilevision.edi;

import io.agilevision.edi.Xml.Element;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static io.agilevision.edi.Xml.el;

/**
 * UN/EDIFACT with the Smooks EDIFACT cartridge and the D96A directory published as
 * {@code org.smooks.cartridges.edi:edifact-schemas:d96a}. No schema of our own is needed:
 * the directory defines every segment, composite and data element.
 */
public final class Edifact {

    /** The namespace of the messages in the D96A directory. */
    public static final String D96A = "http://www.ibm.com/dfdl/edi/un/edifact/D96A";

    private static final Translator PARSER = new Translator("edifact/parse.xml");
    private static final Translator UNPARSER = new Translator("edifact/unparse.xml");
    private static final DateTimeFormatter CCYYMMDD = DateTimeFormatter.BASIC_ISO_DATE;

    private Edifact() {
    }

    /** EDIFACT to XML. */
    public static String toXml(String edifact) {
        return PARSER.translate(edifact);
    }

    /** XML to EDIFACT. */
    public static String toEdifact(String xml) {
        return UNPARSER.translate(xml);
    }

    /** The purchase order as an ORDERS message in its own interchange. */
    public static String orders(PurchaseOrder order, Envelope envelope) {
        return toEdifact(Xml.render(ordersXml(order, envelope), Map.of("D96A", D96A)));
    }

    /** The XML that Smooks writes as an ORDERS message: one element per segment, composite and data element. */
    public static Element ordersXml(PurchaseOrder order, Envelope envelope) {
        List<Element> body = new ArrayList<>();
        body.add(el("BGM",
                el("C002", el("E1001", "220")),               // 220: order
                el("E1004", order.number()),
                el("E1225", "9")));                           // 9: original
        body.add(date("137", order.orderDate()));             // 137: document date
        body.add(date("2", order.deliveryDate()));            // 2: delivery date requested
        body.add(party("BY", order.buyer()));                 // BY: buyer
        body.add(party("DP", order.shipTo()));                // DP: delivery party
        for (int i = 0; i < order.lines().size(); i++) {
            PurchaseOrder.Line line = order.lines().get(i);
            body.add(el("SegGrp-25",
                    el("LIN",
                            el("E1082", String.valueOf(i + 1)),
                            el("C212", el("E7140", line.gtin()), el("E7143", "EN"))),  // EN: EAN/GTIN
                    el("IMD",
                            el("E7077", "F"),                 // F: free-form description
                            el("C273", el("E7008", line.description()))),
                    el("QTY", el("C186", el("E6063", "21"), el("E6060", String.valueOf(line.quantity())))),
                    el("SegGrp-28",
                            el("PRI", el("C509", el("E5125", "AAA"), el("E5118", line.unitPrice().toPlainString()))))));
        }
        body.add(el("UNS", el("E0081", "S")));                // S: the summary section starts
        body.add(el("CNT", el("C270", el("E6069", "2"), el("E6066", String.valueOf(order.lines().size())))));

        // UNT counts the segments from UNH to UNT: UNH, BGM, two DTM, two NAD,
        // four per line (LIN, IMD, QTY, PRI), UNS, CNT and UNT.
        int segments = 9 + 4 * order.lines().size();
        String reference = String.valueOf(envelope.controlNumber());
        return el("D96A:Interchange",
                el("UNB",
                        el("S001", el("E0001", "UNOC"), el("E0002", "3")),       // character set, syntax version
                        el("S002", el("E0004", envelope.sender()), el("E0007", Envelope.QUALIFIER)),
                        el("S003", el("E0010", envelope.receiver()), el("E0007", Envelope.QUALIFIER)),
                        el("S004",
                                el("E0017", envelope.created().format(DateTimeFormatter.ofPattern("yyMMdd"))),
                                el("E0019", envelope.created().format(DateTimeFormatter.ofPattern("HHmm")))),
                        el("E0020", reference)),
                el("D96A:Message",
                        el("UNH",
                                el("E0062", "1"),
                                el("S009", el("E0065", "ORDERS"), el("E0052", "D"), el("E0054", "96A"), el("E0051", "UN"))),
                        el("D96A:ORDERS", body),
                        el("UNT", el("E0074", String.valueOf(segments)), el("E0062", "1"))),
                el("UNZ", el("E0036", "1"), el("E0020", reference)));
    }

    private static Element date(String qualifier, java.time.LocalDate date) {
        return el("DTM", el("C507",
                el("E2005", qualifier),
                el("E2380", date.format(CCYYMMDD)),
                el("E2379", "102")));                         // 102: CCYYMMDD
    }

    private static Element party(String role, PurchaseOrder.Party party) {
        return el("SegGrp-2", el("NAD",
                el("E3035", role),
                el("C082", el("E3039", party.gln()), el("E3055", "9"))));  // 9: GS1 (EAN)
    }
}
