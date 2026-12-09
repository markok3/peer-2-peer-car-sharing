package com.carsharing.renters.application.service.impl;

import com.carsharing.renters.application.config.RentersProperties;
import com.carsharing.renters.application.dto.LicenseCheckStartResponse;
import com.carsharing.renters.application.dto.StartLicenseCheckRequest;
import com.carsharing.renters.application.port.ILicenseVerificationProvider;
import com.carsharing.renters.application.port.LicenseCheckSession;
import com.carsharing.renters.application.service.ILicenseCheckService;
import com.carsharing.renters.domain.exception.RenterAccountNotFoundException;
import com.carsharing.renters.domain.model.LicenseCheckResult;
import com.carsharing.renters.domain.model.RenterAccount;
import com.carsharing.renters.domain.model.RenterId;
import com.carsharing.renters.domain.repository.RenterAccountRepository;
import com.carsharing.shared.domain.ForbiddenOperationException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Starts license checks and applies the provider's decisions. The rules live in {@link RenterAccount}.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class LicenseCheckServiceImpl implements ILicenseCheckService {

    private static final String VERIFICATION_PAGE = "/account/verification";

    private final RenterAccountRepository renters;
    private final ILicenseVerificationProvider provider;
    private final RentersProperties properties;
    private final Clock clock;
    private final LicenseAutoVerification autoVerification;

    @Override
    public LicenseCheckStartResponse start(UUID me, StartLicenseCheckRequest request) {
        RenterAccount renter = load(new RenterId(me));
        renter.ensureCanStartLicenseCheck(today());
        String returnUrl = properties.licenseVerification().appUrl()
                + Objects.requireNonNullElse(request.returnPath(), VERIFICATION_PAGE);
        if (autoVerification.enabled()) {
            // Local development: verified at once; the renter goes straight back to the app.
            autoVerification.approveIfEnabled(renter);
            renters.save(renter);
            return new LicenseCheckStartResponse(renter.getLicenseCheck().checkId(), returnUrl);
        }
        LicenseCheckSession session = provider.startCheck(renter.getId(), renter.getName(), returnUrl);
        renter.startLicenseCheck(session.checkId(), clock.instant(), today());
        renters.save(renter);
        return new LicenseCheckStartResponse(session.checkId(), session.url());
    }

    @Override
    public void receiveDecision(Map<String, String> headers, String body) {
        LicenseCheckResult result = provider.readDecision(headers, body)
                .orElseThrow(() -> new ForbiddenOperationException("Not a decision of the ID verification provider"));
        decided(result);
    }

    @Override
    public void decided(LicenseCheckResult result) {
        renters.findById(result.renterId()).ifPresent(renter -> {
            renter.licenseCheckDecided(result, today(), clock.instant());
            renters.save(renter);
        });
    }

    private RenterAccount load(RenterId id) {
        return renters.findById(id).orElseThrow(() -> new RenterAccountNotFoundException(id));
    }

    private LocalDate today() {
        return LocalDate.now(clock);
    }
}
