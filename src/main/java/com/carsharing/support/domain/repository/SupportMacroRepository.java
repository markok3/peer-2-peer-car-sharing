package com.carsharing.support.domain.repository;

import com.carsharing.support.domain.model.MacroId;
import com.carsharing.support.domain.model.SupportMacro;
import java.util.List;
import java.util.Optional;
import org.springframework.data.repository.Repository;

/** Macros are never deleted; they are retired. Spring Data repository of the {@link SupportMacro} aggregate. */
public interface SupportMacroRepository extends Repository<SupportMacro, MacroId> {

    SupportMacro save(SupportMacro macro);

    Optional<SupportMacro> findById(MacroId id);

    List<SupportMacro> findByActiveTrueOrderByTitleAsc();
}
