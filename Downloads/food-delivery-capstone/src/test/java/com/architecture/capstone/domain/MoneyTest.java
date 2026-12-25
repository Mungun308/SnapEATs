package com.architecture.capstone.domain;

import com.architecture.capstone.domain.vo.Money;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Currency;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MoneyTest {

    @Test
    void rejects_negative_amounts() {
        assertThatThrownBy(() -> Money.mnt(-1)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void normalises_scale_to_currency_minor_units() {
        assertThat(Money.of("10.555", Currency.getInstance("USD")).amount()).isEqualByComparingTo("10.56");
        assertThat(Money.mnt(18_500).amount().scale()).isEqualTo(Money.MNT.getDefaultFractionDigits());
    }

    @Test
    void is_a_value_equal_by_content() {
        assertThat(Money.mnt(5000)).isEqualTo(new Money(new BigDecimal("5000.00"), Money.MNT));
    }

    @Test
    void refuses_to_mix_currencies() {
        assertThatThrownBy(() -> Money.mnt(1).plus(Money.of("1", Currency.getInstance("USD"))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void multiplies_by_quantity() {
        assertThat(Money.mnt(3500).times(3)).isEqualTo(Money.mnt(10_500));
    }
}
