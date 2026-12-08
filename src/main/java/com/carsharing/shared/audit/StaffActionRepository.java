package com.carsharing.shared.audit;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.Repository;

/**
 * The staff audit log: append and search ({@link StaffActionSpecifications}). The table refuses updates and deletes.
 */
public interface StaffActionRepository extends Repository<StaffAction, UUID>, JpaSpecificationExecutor<StaffAction> {

    StaffAction save(StaffAction action);
}
