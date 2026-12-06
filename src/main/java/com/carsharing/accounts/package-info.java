/**
 * Accounts: the two kinds of accounts on the platform, kept fully separate.
 * <ul>
 *   <li>{@code RenterAccount}: people who rent cars, with their driver's license.</li>
 *   <li>{@code HostAccount}: people who list cars.</li>
 * </ul>
 * A renter account never becomes a host account or the other way around; someone who wants both registers twice.
 * Upstream of every other module; it depends on nothing but the shared kernel.
 */
@ApplicationModule(displayName = "Accounts", allowedDependencies = "shared")
package com.carsharing.accounts;

import org.springframework.modulith.ApplicationModule;
