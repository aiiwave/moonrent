package kz.narxoz.carrental.handler;

import java.math.BigDecimal;
import java.util.UUID;
import kz.narxoz.carrental.config.CatalogService;

public record QuoteResponse(UUID carId, String carName, long days, BigDecimal pricePerDay, BigDecimal base,
                            int discountPercent, BigDecimal discount, BigDecimal extras, BigDecimal total,
                            String currency) {

    public static QuoteResponse from(CatalogService.Quoted quoted) {
        return new QuoteResponse(quoted.car().id(), quoted.car().displayName(), quoted.quote().days(),
                quoted.car().pricePerDay(), quoted.quote().base(), quoted.quote().discountPercent(),
                quoted.quote().discount(), quoted.quote().extras(), quoted.quote().total(), "KZT");
    }
}
