package com.carsharing.payments.application.service.impl;

import com.carsharing.payments.application.config.PaymentsProperties;
import com.carsharing.payments.application.dto.PaymentsConfigResponse;
import com.carsharing.payments.application.port.IPaymentGateway;
import com.carsharing.payments.application.service.IPaymentsConfigService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class PaymentsConfigServiceImpl implements IPaymentsConfigService {

    private final IPaymentGateway gateway;
    private final PaymentsProperties properties;

    @Override
    public PaymentsConfigResponse config() {
        return new PaymentsConfigResponse(gateway.provider(), properties.settlementCurrency());
    }
}
