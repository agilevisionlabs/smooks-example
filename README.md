# Parsing and generating EDI with Smooks 2 in Java

The companion project for the agilevision.io article
[X12 vs EDIFACT: Generating and Parsing EDI in Java](https://agilevision.io/blog/generate-electronic-data-interchange-edi-x12-850-using-smooks-v2/).
It writes one purchase order as an EDIFACT `ORDERS` message and as an X12 850,
sends both to [Vendredi](https://vendredi.app), a simulated trading partner,
and reads the acknowledgements and order responses it sends back.

It uses Amazon Corretto 27, Maven 3.10.2, Smooks Core 2.2.1, the Smooks EDI and
EDIFACT cartridges 2.1.0 with the published D96A directory, and Vendredi 0.2.0.

## What is where

| Path | What it does |
| --- | --- |
| `src/main/java/io/agilevision/edi/Edifact.java` | EDIFACT to XML and back, and a purchase order as `ORDERS` |
| `src/main/java/io/agilevision/edi/X12.java` | X12 to XML and back, and a purchase order as an 850 |
| `src/main/resources/edifact/` | Smooks configurations for the D96A directory |
| `src/main/resources/x12/` | Smooks configurations and the DFDL schema for X12 005010 850, 855 and 997 |
| `src/main/java/io/agilevision/edi/OrderExchange.java` | Sends the sample order to Vendredi and prints the replies |
| `vendredi/workspace/` | The simulated suppliers: one speaks EDIFACT, one X12 |
| `src/test/` | Round-trip tests, and a test of the exchange with Vendredi |

## Run everything with Docker Compose

```sh
docker compose run --rm --use-aliases app
```

Compose builds two images: the Java toolchain, and Vendredi running headless
with the workspace in `vendredi/workspace`. It starts Vendredi, waits until it
is healthy, then runs `mvn verify` with every test, including the exchange with
both simulated suppliers. The first run needs internet access to download the
toolchain, Vendredi and the Maven dependencies.

To see the exchange itself, run the example program:

```sh
docker compose run --rm --use-aliases app mvn -q compile exec:java
```

It prints the `ORDERS` it sends, the `CONTRL` and `ORDRSP` that the EDIFACT
supplier returns, then the 850, 997 and 855 of the X12 exchange. Vendredi keeps
running between runs; stop it with `docker compose down`.

Vendredi posts its replies to `http://app:8181`. `--use-aliases` makes the
`run` container answer to the service name `app`; without it, the replies cannot
be delivered and the exchange test times out.

## Develop in a container

Open this folder in VS Code with the Dev Containers extension and select
**Dev Containers: Reopen in Container**. The devcontainer starts Vendredi next
to the Java container and runs `mvn verify` on creation. Rerun the tests with
`mvn verify`, and the example with `mvn -q compile exec:java`.

## Build without Vendredi

```sh
docker build --pull -t agilevision/smooks-example .
```

The image build runs `mvn verify` too. Without `VENDREDI_URL` the exchange test
is skipped, and the EDIFACT and X12 tests run offline:

```sh
docker run --rm agilevision/smooks-example mvn -o -q test
```

## Watch the traffic in Vendredi

Vendredi's desktop app shows each exchange segment by segment, with validation
findings. Download it from [vendredi.app](https://vendredi.app), open
`vendredi/workspace` as a workspace, and change the partners' `send` URLs in
`vendredi.toml` to `http://127.0.0.1:8181/...`. Then run `OrderExchange` on your
machine with `VENDREDI_URL=http://127.0.0.1:8180`. Stop the container first:
the app and the container both listen on port 8180.

To try a failure, give a supplier another case. Vendredi's
[starter cases](https://github.com/agilevisionlabs/vendredi/tree/main/examples/cases)
reject orders, answer late, fail over HTTP or send malformed replies. Install
them into the workspace, with the app or the CLI, and make one active:

```sh
vendredi case import vendredi/workspace https://raw.githubusercontent.com/agilevisionlabs/vendredi/main/examples/cases/catalog.json
vendredi case use vendredi/workspace "X12 supplier" x12-reject-850
```

For the Compose setup, rebuild the simulator afterwards with
`docker compose up -d --build vendredi`.

## License

[Apache License 2.0](LICENSE)
