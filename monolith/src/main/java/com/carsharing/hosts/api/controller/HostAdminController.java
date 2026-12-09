package com.carsharing.hosts.api.controller;

import com.carsharing.hosts.application.dto.ReinstateAccountRequest;
import com.carsharing.hosts.application.dto.HostAccountResponse;
import com.carsharing.hosts.application.dto.HostSearchResponse;
import com.carsharing.hosts.application.dto.RestrictAccountRequest;
import com.carsharing.hosts.application.service.IHostAccountService;
import com.carsharing.hosts.domain.enums.HostStatus;
import com.carsharing.shared.security.CurrentAccount;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Back office for host accounts. HTTP only. Spring Security lets only staff tokens (role {@code STAFF}) in;
 * termination needs a supervisor. Every call is in the staff audit log.
 */
@RestController
@RequestMapping("/api/v1/admin/hosts")
@RequiredArgsConstructor
public class HostAdminController {

    private final IHostAccountService hostAccountService;

    @GetMapping
    public HostSearchResponse search(@RequestParam(required = false) String q,
                                       @RequestParam(required = false) HostStatus status,
                                       @RequestParam(defaultValue = "0") int page,
                                       @RequestParam(defaultValue = "20") int size) {
        return hostAccountService.search(q, status, page, size);
    }

    @GetMapping("/{hostId}")
    public HostAccountResponse get(@PathVariable UUID hostId) {
        return hostAccountService.getHost(hostId);
    }

    @PostMapping("/{hostId}/suspension")
    public HostAccountResponse suspend(@PathVariable UUID hostId, @CurrentAccount UUID staff,
                                         @Valid @RequestBody RestrictAccountRequest request) {
        return hostAccountService.suspend(hostId, staff, request);
    }

    @PostMapping("/{hostId}/termination")
    public HostAccountResponse terminate(@PathVariable UUID hostId, @CurrentAccount UUID staff,
                                           @Valid @RequestBody RestrictAccountRequest request) {
        return hostAccountService.terminate(hostId, staff, request);
    }

    @PostMapping("/{hostId}/reinstatement")
    public HostAccountResponse reinstate(@PathVariable UUID hostId, @CurrentAccount UUID staff,
                                           @Valid @RequestBody ReinstateAccountRequest request) {
        return hostAccountService.reinstate(hostId, staff, request);
    }
}
