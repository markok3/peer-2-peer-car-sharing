package com.carsharing.support.api.controller;

import com.carsharing.shared.security.AuthenticatedUser;
import com.carsharing.shared.security.CurrentAccount;
import com.carsharing.support.application.dto.AgentResponse;
import com.carsharing.support.application.service.ISupportAgentService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** HTTP only. Support agents (STAFF only). {@code PUT /me} links the calling staff member on login (idempotent). */
@RestController
@RequestMapping("/api/v1/admin/support/agents")
@RequiredArgsConstructor
public class SupportAgentController {

    private final ISupportAgentService supportAgentService;

    @GetMapping
    public List<AgentResponse> all() {
        return supportAgentService.all();
    }

    @PutMapping("/me")
    public AgentResponse linkMe(@CurrentAccount AuthenticatedUser staff) {
        return supportAgentService.linkMe(staff);
    }
}
