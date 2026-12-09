package com.carsharing.balances.application.service.impl;

import com.carsharing.balances.application.service.IPayoutHostService;
import com.carsharing.balances.domain.model.HostId;
import com.carsharing.balances.domain.model.PayoutHost;
import com.carsharing.balances.domain.repository.PayoutHostRepository;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Copies Hosts' facts into Balances' {@link PayoutHost}: load (or open) the copy, apply, save. Decides no rule. */
@Service
@Transactional
@RequiredArgsConstructor
public class PayoutHostServiceImpl implements IPayoutHostService {

    private final PayoutHostRepository payoutHosts;

    @Override
    public void emailReported(HostId hostId, String email, Instant asOf) {
        PayoutHost host = payoutHosts.findById(hostId)
                .map(known -> {
                    known.emailIs(email, asOf);
                    return known;
                })
                .orElseGet(() -> PayoutHost.reachableAt(hostId, email, asOf));
        payoutHosts.save(host);
    }
}
