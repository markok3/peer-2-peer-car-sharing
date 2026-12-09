/**
 * Shared kernel: the few building blocks every module uses (aggregate base class, domain events, the value
 * objects several contexts share: Money, DateRange, Email, PersonName; domain exceptions, auditing and soft-delete
 * base entity, error handling, the security setup and CurrentUser).
 * Keep it tiny. It must never depend on another module.
 */
@ApplicationModule(displayName = "Shared Kernel", type = ApplicationModule.Type.OPEN)
package com.carsharing.shared;

import org.springframework.modulith.ApplicationModule;
