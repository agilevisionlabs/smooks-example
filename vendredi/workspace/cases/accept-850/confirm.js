// Answers each 850 with an 855 that accepts every line as ordered.
function confirm(interchange, api) {
    for (const group of interchange.groups) {
        for (const order of group.messages) {
            const beg = order.segments.find(s => s[0] === "BEG");
            const reply = [["BAK", "00", "AD", beg[3], beg[5]]];  // AD acknowledge with detail, no change
            let lines = 0;
            for (const s of order.segments) {
                if (s[0] === "PO1") {
                    lines++;
                    reply.push(["PO1", s[1], s[2], s[3], s[4], "", s[6], s[7]]);
                    reply.push(["ACK", "IA", s[2], s[3]]);  // IA item accepted
                }
            }
            reply.push(["CTT", String(lines)]);
            api.log("Confirming " + beg[3] + " with " + lines + " lines");
            api.send(api.build("855", group.version, reply));
        }
    }
}
