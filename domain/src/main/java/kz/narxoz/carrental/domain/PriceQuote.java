package kz.narxoz.carrental.domain;

import java.math.BigDecimal;

public record PriceQuote(long days, BigDecimal base, int discountPercent, BigDecimal discount,
                         BigDecimal extras, BigDecimal total) {
}
