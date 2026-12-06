package com.carsharing.hosts.api.controller;

import com.carsharing.hosts.application.dto.HostAccountResponse;
import com.carsharing.hosts.application.service.IHostAccountService;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Back office for host accounts. HTTP only. Spring Security lets only staff tokens (role {@code ADMIN}) in.
 */
@RestController
@RequestMapping("/api/v1/admin/hosts")
@RequiredArgsConstructor
public class HostAdminController {

    private final IHostAccountService hostAccountService;

    @GetMapping("/{hostId}")
    public HostAccountResponse get(@PathVariable UUID hostId) {
        return hostAccountService.getHost(hostId);
    }

    @PostMapping("/{hostId}/suspension")
    public HostAccountResponse suspend(@PathVariable UUID hostId) {
        return hostAccountService.suspend(hostId);
    }
}
