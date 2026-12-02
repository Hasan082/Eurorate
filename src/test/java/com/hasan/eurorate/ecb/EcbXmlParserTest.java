package com.hasan.eurorate.ecb;

import io.micrometer.core.instrument.util.IOUtils;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EcbXmlParserTest {
    private final EcbXmlParser parser = new EcbXmlParser();

    @Test
    void parseSampleFile() throws IOException {
        String xml = readSample();

        EcbSnapshot snapshot = parser.parse(xml);
        assertThat(snapshot.date()).isEqualTo(LocalDate.of(2026, 12, 1));
        assertThat(snapshot.rates()).hasSize(29);
        assertThat(snapshot.rates().get("USD")).isEqualByComparingTo(new BigDecimal("1.0907"));
        assertThat(snapshot.rates()).doesNotContainKey("EUR");
    }

    @Test
    void rejectsDocTypeToPreventXxe() {
        String xml = """
                <?xml version="1.0" encoding="UTF-8"?>
                <!DOCTYPE foo [<!ENTITY xxe SYSTEM "file:///etc/passwd">]>
                <Envelope xmlns="http://www.ecb.int/vocabulary/2002-08-01/eurofxref">
                  <Cube><Cube time="2026-12-01"><Cube currency="USD" rate="1.0"/></Cube></Cube>
                </Envelope>
                """;
        assertThatThrownBy(() -> parser.parse(xml))
                .isInstanceOf(EcbParseException.class)
                .hasStackTraceContaining("DOCTYPE is disallowed");
    }

    private String readSample() throws IOException {
        try (InputStream in = getClass().getResourceAsStream("/ecb/eurofxref-daily.xml")) {
            assertThat(in).as("Sample File").isNotNull();
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }


}