package com.carsharing.support.application.service;

import com.carsharing.support.application.dto.MacroRequest;
import com.carsharing.support.application.dto.MacroResponse;
import java.util.List;
import java.util.UUID;

/** Saved replies for agents. */
public interface ISupportMacroService {

    List<MacroResponse> active();

    MacroResponse create(MacroRequest request);

    MacroResponse revise(UUID macroId, MacroRequest request);

    MacroResponse retire(UUID macroId);
}
