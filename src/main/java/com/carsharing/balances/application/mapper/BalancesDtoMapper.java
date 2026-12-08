package com.carsharing.balances.application.mapper;

import com.carsharing.balances.application.dto.AmountResponse;
import com.carsharing.balances.application.dto.EarningsHistoryResponse;
import com.carsharing.balances.application.dto.HostBalanceResponse;
import com.carsharing.balances.application.dto.HostEarningResponse;
import com.carsharing.balances.application.dto.PayoutAccountResponse;
import com.carsharing.balances.application.dto.PayoutResponse;
import com.carsharing.balances.application.dto.StaffPayoutResponse;
import com.carsharing.balances.domain.model.EarningsHistory;
import com.carsharing.balances.domain.model.HostBalance;
import com.carsharing.balances.domain.model.HostEarning;
import com.carsharing.balances.domain.model.Payout;
import com.carsharing.balances.domain.model.PayoutAccount;
import com.carsharing.shared.infrastructure.config.SharedMappingConfig;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.Currency;
import java.util.List;
import java.util.Objects;
import org.mapstruct.Context;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(config = SharedMappingConfig.class)
public interface BalancesDtoMapper {

    @Mapping(target = "pending", expression = "java(amount(balance.getPendingMinor(), balance.getId().currency()))")
    @Mapping(target = "available",
            expression = "java(amount(Math.max(0, balance.getAvailableMinor()), balance.getId().currency()))")
    @Mapping(target = "owed", expression = "java(amount(balance.debtMinor(), balance.getId().currency()))")
    @Mapping(target = "paidOut", expression = "java(amount(balance.getPaidOutMinor(), balance.getId().currency()))")
    @Mapping(target = "underDispute",
            expression = "java(amount(balance.getDisputedMinor(), balance.getId().currency()))")
    @Mapping(target = "frozenReason", expression = "java(balance.frozenReasonForHost())")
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

    @Mapping(target = "thisMonth", expression = "java(amount(history.thisMonthMinor(), history.currency()))")
    @Mapping(target = "lastMonth", expression = "java(amount(history.lastMonthMinor(), history.currency()))")
    @Mapping(target = "months", expression = "java(toMonthResponses(history.months(), history.currency()))")
    @Mapping(target = "cars", expression = "java(toCarResponses(history.cars(), history.currency()))")
    EarningsHistoryResponse toHistoryResponse(EarningsHistory history);

    @Mapping(target = "earned", expression = "java(amount(month.earnedMinor(), currency))")
    EarningsHistoryResponse.Month toMonthResponse(EarningsHistory.MonthEarnings month, @Context String currency);

    List<EarningsHistoryResponse.Month> toMonthResponses(List<EarningsHistory.MonthEarnings> months,
                                                         @Context String currency);

    @Mapping(target = "earned", expression = "java(amount(car.earnedMinor(), currency))")
    EarningsHistoryResponse.Car toCarResponse(EarningsHistory.CarEarnings car, @Context String currency);

    List<EarningsHistoryResponse.Car> toCarResponses(List<EarningsHistory.CarEarnings> cars,
                                                     @Context String currency);

    default String toMonth(YearMonth month) {
        return month.toString();
    }

    /** A host without an account is NOT_STARTED. */
    default PayoutAccountResponse toResponse(PayoutAccount account, String provider) {
        if (Objects.isNull(account)) {
            return new PayoutAccountResponse("NOT_STARTED", 0, null, provider);
        }
        return new PayoutAccountResponse(account.getStatus().name(), account.getRequirementsDue(),
                account.getReadySince(), provider);
    }

    /** A payout with the trip it paid for ({@code earning} may be missing for old trips beyond the latest 100). */
    default PayoutResponse toResponse(Payout payout, HostEarning earning) {
        boolean known = Objects.nonNull(earning);
        return new PayoutResponse(payout.getId().value(), payout.getBookingId().value(),
                known ? earning.getCarName() : null, known ? earning.getTripStart() : null,
                known ? earning.getTripEnd() : null, amount(payout.getAmountMinor(), payout.getCurrency()),
                payout.getStatus().name(), payout.getRequestedAt(), payout.getSentAt());
    }

    /** A payout for staff: with its attempts and the provider's last refusal. */
    default StaffPayoutResponse toStaffResponse(Payout payout, HostEarning earning) {
        boolean known = Objects.nonNull(earning);
        return new StaffPayoutResponse(payout.getId().value(), payout.getBookingId().value(),
                payout.getEarningId().value(), known ? earning.getCarName() : null,
                known ? earning.getTripStart() : null, known ? earning.getTripEnd() : null,
                amount(payout.getAmountMinor(), payout.getCurrency()), payout.getStatus().name(), payout.getAttempts(),
                payout.getRequestedAt(), payout.getSentAt(), payout.getFailedAt(), payout.getFailureReason());
    }

    /** Minor units (cents) to the API's decimal amount. */
    default AmountResponse amount(long minor, String currency) {
        return new AmountResponse(BigDecimal.valueOf(minor, Currency.getInstance(currency).getDefaultFractionDigits()),
                currency);
    }
}
