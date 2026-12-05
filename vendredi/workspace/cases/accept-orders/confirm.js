// Answers an ORDERS with an ORDRSP that accepts every line as ordered.
function confirm(interchange, api) {
    const order = interchange.groups[0].messages[0];
    const bgm = order.segments.find(s => s[0] === "BGM");
    const today = new Date(api.now()).toISOString().slice(0, 10).replaceAll("-", "");

    const reply = [
        ["BGM", "231", bgm[2], "29"],          // 231 order response, 29 accepted without amendment
        ["DTM", ["137", today, "102"]],
        ["RFF", ["ON", bgm[2]]],               // the buyer's order number
    ];
    let lines = 0;
    for (const s of order.segments) {
        if (s[0] === "LIN") {
            lines++;
            reply.push(["LIN", s[1], "5", s[3]]);  // 5 accepted without amendment
        } else if (s[0] === "QTY") {
            reply.push(["QTY", ["21", s[1][1]]]);
        }
    }
    reply.push(["UNS", "S"]);
    reply.push(["CNT", ["2", String(lines)]]);
    api.log("Confirming " + bgm[2] + " with " + lines + " lines");
    api.send(api.build("ORDRSP", order.version, reply));
}
