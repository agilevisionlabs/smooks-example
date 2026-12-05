package io.agilevision.edi;

import org.smooks.Smooks;
import org.smooks.io.sink.StringSink;
import org.smooks.io.source.StringSource;

/** Runs a Smooks configuration over a string. One Smooks instance is safe to share between threads. */
final class Translator {

    private final Smooks smooks;

    Translator(String config) {
        try {
            smooks = new Smooks(config);
        } catch (Exception e) {
            throw new IllegalStateException("Cannot load Smooks configuration " + config, e);
        }
    }

    String translate(String input) {
        StringSink sink = new StringSink();
        smooks.filterSource(new StringSource(input), sink);
        return sink.getResult();
    }
}
