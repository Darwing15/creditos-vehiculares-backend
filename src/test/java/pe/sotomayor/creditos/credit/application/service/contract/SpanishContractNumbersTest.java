package pe.sotomayor.creditos.credit.application.service.contract;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class SpanishContractNumbersTest {

    @Test
    void shouldIncludeCentsWhenWritingAContractualAmount() {
        /* Arrange */
        var amount = new BigDecimal("21001.26");

        /* Act */
        var printed = SpanishContractNumbers.solesInWords(amount);

        /* Assert */
        assertThat(printed).isEqualTo("veintiún mil un con 26/100");
    }

    @Test
    void shouldUseSingularMillionWhenAmountIsOneMillion() {
        /* Arrange */
        var amount = new BigDecimal("1000000.00");

        /* Act */
        var printed = SpanishContractNumbers.solesInWords(amount);

        /* Assert */
        assertThat(printed).isEqualTo("un millón con 00/100");
    }
}
