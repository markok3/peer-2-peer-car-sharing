package com.carsharing.balances.application.mapper;

import com.carsharing.balances.application.dto.AmountResponse;
import com.carsharing.balances.application.dto.HostBalanceResponse;
import com.carsharing.balances.application.dto.HostEarningResponse;
import com.carsharing.balances.domain.model.HostBalance;
import com.carsharing.balances.domain.model.HostEarning;
import com.carsharing.shared.infrastructure.config.SharedMappingConfig;
import java.math.BigDecimal;
import java.util.Currency;
import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(config = SharedMappingConfig.class)
public interface BalancesDtoMapper {

    @Mapping(target = "pending", expression = "java(amount(balance.getPendingMinor(), balance.getId().currency()))")
    @Mapping(target = "available",
            expression = "java(amount(Math.max(0, balance.getAvailableMinor()), balance.getId().currency()))")
    @Mapping(target = "owed", expression = "java(amount(balance.debtMinor(), balance.getId().currency()))")
    @Mapping(target = "paidOut", expression = "java(amount(balance.getPaidOutMinor(), balance.getId().currency()))")
    HostBalanceResponse toResponse(HostBalance balance);

    @Mapping(target = "id", source = "id.value")
    @Mapping(target = "bookingId", source = "bookingId.value")
    @Mapping(target = "gross", expression = "java(amount(earning.getGrossMinor(), earning.getCurrency()))")
    @Mapping(target = "fee", expression = "java(amount(earning.getFeeMinor(), earning.getCurrency()))")
    @Mapping(target = "feePercent", expression = "java(earning.getFeeBasisPoints() / 100.0)")
    @Mapping(target = "refunded", expression = "java(amount(earning.getRefundedGrossMinor(), earning.getCurrency()))")
    @Mapping(target = "net", expression = "java(amount(earning.remainingNetMinor(), earning.getCurrency()))")
    HostEarningResponse toResponse(HostEarning earning);

    List<HostEarningResponse> toResponses(List<HostEarning> earnings);

    /** Minor units (cents) to the API's decimal amount. */
    default AmountResponse amount(long minor, String currency) {
        return new AmountResponse(BigDecimal.valueOf(minor, Currency.getInstance(currency).getDefaultFractionDigits()),
                currency);
    }
}
