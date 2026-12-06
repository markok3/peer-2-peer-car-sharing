/**
 * Published language of Media: events other modules may listen to. They carry ids and plain values only.
 * Events that only drive Media's own processing ({@code ImageUploaded}, {@code ImageReprocessingRequested}) live in
 * {@code domain.event} and are not part of this contract.
 */
@NamedInterface("events")
package com.carsharing.media.events;

import org.springframework.modulith.NamedInterface;
