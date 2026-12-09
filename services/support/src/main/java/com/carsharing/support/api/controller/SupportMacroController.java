package com.carsharing.support.api.controller;

import com.carsharing.support.application.dto.MacroRequest;
import com.carsharing.support.application.dto.MacroResponse;
import com.carsharing.support.application.service.ISupportMacroService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** HTTP only. Saved replies (STAFF only). Retiring keeps the macro, it only stops being offered. */
@RestController
@RequestMapping("/api/v1/admin/support/macros")
@RequiredArgsConstructor
public class SupportMacroController {

    private final ISupportMacroService supportMacroService;

    @GetMapping
    public List<MacroResponse> active() {
        return supportMacroService.active();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MacroResponse create(@Valid @RequestBody MacroRequest request) {
        return supportMacroService.create(request);
    }

    @PutMapping("/{macroId}")
    public MacroResponse revise(@PathVariable UUID macroId, @Valid @RequestBody MacroRequest request) {
        return supportMacroService.revise(macroId, request);
    }

    @PostMapping("/{macroId}/retirement")
    public MacroResponse retire(@PathVariable UUID macroId) {
        return supportMacroService.retire(macroId);
    }
}
