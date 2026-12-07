package com.carsharing.support.application.service.impl;

import com.carsharing.support.application.dto.MacroRequest;
import com.carsharing.support.application.dto.MacroResponse;
import com.carsharing.support.application.mapper.SupportDtoMapper;
import com.carsharing.support.application.service.ISupportMacroService;
import com.carsharing.support.domain.exception.SupportMacroNotFoundException;
import com.carsharing.support.domain.model.MacroId;
import com.carsharing.support.domain.model.SupportMacro;
import com.carsharing.support.domain.repository.SupportMacroRepository;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Agents' saved replies. */
@Service
@Transactional
@RequiredArgsConstructor
public class SupportMacroServiceImpl implements ISupportMacroService {

    private final SupportMacroRepository macros;
    private final SupportDtoMapper mapper;

    @Override
    @Transactional(readOnly = true)
    public List<MacroResponse> active() {
        return mapper.toMacros(macros.findByActiveTrueOrderByTitleAsc());
    }

    @Override
    public MacroResponse create(MacroRequest request) {
        return mapper.toMacro(macros.save(SupportMacro.create(MacroId.newId(), request.title(), request.body())));
    }

    @Override
    public MacroResponse revise(UUID macroId, MacroRequest request) {
        SupportMacro macro = load(macroId);
        macro.revise(request.title(), request.body());
        return mapper.toMacro(macros.save(macro));
    }

    @Override
    public MacroResponse retire(UUID macroId) {
        SupportMacro macro = load(macroId);
        macro.retire();
        return mapper.toMacro(macros.save(macro));
    }

    private SupportMacro load(UUID macroId) {
        MacroId id = mapper.toMacroId(macroId);
        return macros.findById(id).orElseThrow(() -> new SupportMacroNotFoundException(id));
    }
}
