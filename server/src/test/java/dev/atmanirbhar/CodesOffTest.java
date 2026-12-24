package dev.atmanirbhar;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CodesOffTest {
    @Test
    void withoutTestCodesNobodyIsShownACode() {
        Accounts accounts = new Accounts(null, new AppProperties(false, "", true, false, 1));
        assertThatThrownBy(() -> accounts.sendCode("9000000002")).isInstanceOfSatisfying(ApiException.class,
                e -> assertThat(e.getStatusCode().value()).isEqualTo(503));
    }
}
