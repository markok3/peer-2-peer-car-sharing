package com.carsharing.payments.application.mapper;

import com.carsharing.payments.application.dto.PaymentMethodResponse;
import com.carsharing.payments.domain.model.RenterId;
import com.carsharing.payments.domain.model.SavedCard;
import com.carsharing.payments.domain.model.SavedCardId;
import com.carsharing.shared.infrastructure.config.SharedMappingConfig;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(config = SharedMappingConfig.class)
public interface PaymentMethodDtoMapper {

    @Mapping(target = "id", source = "card.id.value")
    @Mapping(target = "brand", source = "card.details.brand")
    @Mapping(target = "last4", source = "card.details.last4")
    @Mapping(target = "expMonth", source = "card.details.expMonth")
    @Mapping(target = "expYear", source = "card.details.expYear")
    @Mapping(target = "holderName", source = "card.details.holderName")
    @Mapping(target = "isDefault", source = "card.defaultCard")
    @Mapping(target = "canRemove", expression = "java(!inOpenPayment)")
    @Mapping(target = "removalBlockedReason",
            expression = "java(inOpenPayment ? PaymentMethodResponse.IN_OPEN_PAYMENT : null)")
    PaymentMethodResponse toResponse(SavedCard card, boolean inOpenPayment);

    default List<PaymentMethodResponse> toResponses(List<SavedCard> cards, Set<SavedCardId> cardsInOpenPayments) {
        return cards.stream().map(card -> toResponse(card, cardsInOpenPayments.contains(card.getId()))).toList();
    }

    default RenterId toRenterId(UUID id) {
        return new RenterId(id);
    }

    default SavedCardId toSavedCardId(UUID id) {
        return new SavedCardId(id);
    }
}
