package com.carsharing.booking.application.service.impl;

import com.carsharing.booking.application.dto.BookingResponse;
import com.carsharing.booking.application.dto.StaffBookingResponse;
import com.carsharing.booking.application.dto.StaffBookingSearchResponse;
import com.carsharing.booking.application.dto.SupportCancelBookingRequest;
import com.carsharing.booking.application.mapper.BookingDtoMapper;
import com.carsharing.booking.application.service.IBookingStaffService;
import com.carsharing.booking.domain.enums.BookingStatus;
import com.carsharing.booking.domain.exception.BookingNotFoundException;
import com.carsharing.booking.domain.model.Booking;
import com.carsharing.booking.domain.model.BookingId;
import com.carsharing.booking.domain.model.HostId;
import com.carsharing.booking.domain.model.TripHost;
import com.carsharing.booking.domain.repository.BookingRepository;
import com.carsharing.booking.domain.repository.BookingStaffSpecifications;
import com.carsharing.booking.domain.repository.TripHostRepository;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Staff use cases on bookings (support v6). Thin: the rules live in {@link Booking#cancelBySupport}. */
@Service
@Transactional
@RequiredArgsConstructor
public class BookingStaffServiceImpl implements IBookingStaffService {

    private static final int MAX_PAGE = 50;

    private final BookingRepository bookings;
    private final TripHostRepository tripHosts;
    private final BookingDtoMapper mapper;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public StaffBookingSearchResponse search(UUID bookingId, UUID renterId, UUID hostId, UUID listingId,
                                             BookingStatus status, int page, int size) {
        Page<Booking> found = bookings.findAll(Specification.allOf(
                        BookingStaffSpecifications.withId(bookingId), BookingStaffSpecifications.ofRenter(renterId),
                        BookingStaffSpecifications.ofHost(hostId), BookingStaffSpecifications.ofCar(listingId),
                        BookingStaffSpecifications.withStatus(status)),
                PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE),
                        Sort.by(Sort.Direction.DESC, "period.startDate", "placedAt")));
        return new StaffBookingSearchResponse(withHosts(found.getContent()), found.getNumber(), found.getSize(),
                found.getTotalElements(), found.getTotalPages());
    }

    @Override
    @Transactional(readOnly = true)
    public StaffBookingResponse get(UUID bookingId) {
        return respond(load(bookingId));
    }

    @Override
    public StaffBookingResponse cancel(UUID bookingId, UUID staffId, SupportCancelBookingRequest request) {
        Booking booking = load(bookingId);
        booking.cancelBySupport(staffId, request.reason(), request.message(), clock.instant());
        return respond(bookings.save(booking));
    }

    private StaffBookingResponse respond(Booking booking) {
        return new StaffBookingResponse(withHosts(List.of(booking)).getFirst(), booking.getPaymentAuthorizationId(),
                booking.getAnsweredAt(), booking.getPickUpRemindedAt(), booking.getReturnRemindedAt());
    }

    private List<BookingResponse> withHosts(List<Booking> found) {
        Map<HostId, TripHost> hosts = tripHosts.findAllByIdIn(found.stream().map(Booking::getHostId).distinct()
                .toList()).stream().collect(Collectors.toMap(TripHost::getId, host -> host));
        return found.stream()
                .map(booking -> Optional.ofNullable(hosts.get(booking.getHostId()))
                        .map(host -> mapper.toResponse(booking).withHost(host.getFirstName(),
                                host.getPhotoThumbnailUrl()))
                        .orElseGet(() -> mapper.toResponse(booking)))
                .toList();
    }

    private Booking load(UUID bookingId) {
        BookingId id = mapper.toBookingId(bookingId);
        return bookings.findById(id).orElseThrow(() -> new BookingNotFoundException(id));
    }
}
