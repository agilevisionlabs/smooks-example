package io.agilevision.edi;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/**
 * Who sends an interchange to whom, its control number and when it was created.
 * Both EDIFACT (UNB/UNZ) and X12 (ISA/IEA) wrap every transmission in such an envelope.
 *
 * @param sender        the sender's interchange ID, here with the mutually defined qualifier ZZ
 * @param receiver      the receiver's interchange ID
 * @param controlNumber unique per sender: partners use it to detect duplicates and match acknowledgements
 */
public record Envelope(String sender, String receiver, long controlNumber, LocalDateTime created) {

    public static final String QUALIFIER = "ZZ";

    /** An envelope created now, with a control number taken from the clock. */
    public static Envelope now(String sender, String receiver) {
        LocalDateTime now = LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES);
        return new Envelope(sender, receiver, System.currentTimeMillis() % 1_000_000_000L, now);
    }
}
