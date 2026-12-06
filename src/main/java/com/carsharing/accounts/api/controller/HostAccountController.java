package com.carsharing.accounts.api.controller;

import com.carsharing.accounts.application.dto.HostAccountResponse;
import com.carsharing.accounts.application.dto.RegisterAccountRequest;
import com.carsharing.accounts.application.dto.RenameAccountRequest;
import com.carsharing.accounts.application.service.IHostAccountService;
import com.carsharing.shared.api.ApiHeaders;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * HTTP only. The acting account is passed in the {@code X-Account-Id} header until authentication is added.
 */
@RestController
@RequestMapping("/api/v1/hosts")
@RequiredArgsConstructor
public class HostAccountController {

    private final IHostAccountService hostAccountService;

    @PostMapping
    public ResponseEntity<HostAccountResponse> register(@Valid @RequestBody RegisterAccountRequest request) {
        HostAccountResponse host = hostAccountService.register(request);
        return ResponseEntity.created(URI.create("/api/v1/hosts/" + host.id())).body(host);
    }

    @GetMapping("/{hostId}")
    public HostAccountResponse get(@PathVariable UUID hostId) {
        return hostAccountService.getHost(hostId);
    }

    @PutMapping("/{hostId}/name")
    public HostAccountResponse rename(@RequestHeader(ApiHeaders.ACCOUNT_ID) UUID actor, @PathVariable UUID hostId,
                                      @Valid @RequestBody RenameAccountRequest request) {
        return hostAccountService.rename(actor, hostId, request);
    }

    @PostMapping("/{hostId}/deactivation")
    public HostAccountResponse deactivate(@RequestHeader(ApiHeaders.ACCOUNT_ID) UUID actor,
                                          @PathVariable UUID hostId) {
        return hostAccountService.deactivate(actor, hostId);
    }
}
