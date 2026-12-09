package com.carsharing.booking.application.service.impl;

import com.carsharing.booking.PaymentAuthorizations;
import com.carsharing.booking.TripDeposits;
import com.carsharing.booking.TripInspections;
import com.carsharing.booking.application.config.BookingProperties;
import com.carsharing.booking.application.dto.AcceptEarlyReturnRequest;
import com.carsharing.booking.application.dto.BookingResponse;
import com.carsharing.booking.application.dto.DeclineEarlyReturnRequest;
import com.carsharing.booking.application.dto.RequestEarlyReturnRequest;
import com.carsharing.booking.application.dto.CancelBookingRequest;
import com.carsharing.booking.application.dto.CreateBookingRequest;
import com.carsharing.booking.application.dto.DeclineBookingRequest;
import com.carsharing.booking.application.enums.BookingRole;
import com.carsharing.booking.application.mapper.BookingDtoMapper;
import com.carsharing.booking.application.service.IBookingService;
import com.carsharing.booking.domain.enums.BookingMode;
import com.carsharing.booking.domain.enums.BookingStatus;
import com.carsharing.booking.domain.exception.BookingNotFoundException;
import com.carsharing.booking.domain.exception.CarNotBookableException;
import com.carsharing.booking.domain.exception.RenterCannotBookException;
import com.carsharing.booking.domain.model.Booking;
import com.carsharing.booking.domain.model.BookingId;
import com.carsharing.booking.domain.model.CarCalendar;
import com.carsharing.booking.domain.model.HostId;
import com.carsharing.booking.domain.model.TripHost;
import com.carsharing.booking.domain.model.ListingId;
import com.carsharing.booking.domain.model.DeliveryPoint;
import com.carsharing.booking.domain.model.PaymentHold;
import com.carsharing.booking.domain.model.Renter;
import com.carsharing.booking.domain.model.RenterId;
import com.carsharing.booking.domain.repository.BookingRepository;
import com.carsharing.booking.domain.repository.CarCalendarRepository;
import com.carsharing.booking.domain.repository.TripHostRepository;
import com.carsharing.booking.domain.repository.RenterRepository;
import com.carsharing.shared.domain.BusinessRuleViolationException;
import com.carsharing.shared.domain.DateRange;
import com.carsharing.shared.domain.Money;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Use cases of the Booking module (see {@link IBookingService}). Orchestrates; the rules live in {@link CarCalendar}
 * and {@link Booking}.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class BookingServiceImpl implements IBookingService {

    private final CarCalendarRepository calendars;
    private final BookingRepository bookings;
    private final RenterRepository renters;
    private final TripHostRepository tripHosts;
    private final BookingDtoMapper mapper;
    private final Clock clock;
    private final BookingProperties properties;
    private final TripInspections tripInspections;
    private final TripDeposits tripDeposits;
    private final PaymentAuthorizations paymentAuthorizations;

    @Override
    public BookingResponse book(UUID actor, String firstName, CreateBookingRequest request) {
        RenterId renterId = mapper.toRenterId(actor);
        ListingId listingId = mapper.toListingId(request.listingId());
        DateRange period = mapper.toPeriod(request);
        Renter renter = renters.findById(renterId).orElseThrow(() -> new RenterCannotBookException(renterId));
        renter.ensureCanRent(period);
        CarCalendar calendar = calendars.findById(listingId)
                .orElseThrow(() -> new CarNotBookableException(listingId));

        PaymentHold payment = paymentHold(request.paymentAuthorizationId());
        DeliveryPoint delivery = mapper.toDeliveryPoint(request.delivery());

        BookingId bookingId = BookingId.newId();
        Instant now = clock.instant();
        if (calendar.getTerms().bookingMode() == BookingMode.REQUEST) {
            calendar.ensureBookable(period, now, properties.zone(), properties.sameDayBooking());
            Booking pending = Booking.placeRequest(bookingId, calendar, renterId, firstName, period, now,
                    properties.requestResponseWindow(), properties.zone(), payment, properties.paymentRequired(),
                    delivery);
            return withHost(mapper.toResponse(bookings.save(pending)));
        }
        calendar.reserve(bookingId, period, now, properties.zone(), properties.sameDayBooking());
        Booking booking = Booking.placeInstant(bookingId, calendar, renterId, firstName, period, now, payment,
                properties.paymentRequired(), delivery);
        calendars.save(calendar);
        return withHost(mapper.toResponse(bookings.save(booking)));
    }

    /**
     * Changes only the booking. Its {@code BookingCancelled} event frees the dates on the car's calendar afterwards
     * ({@code BookingEventsListener}), so each transaction changes one aggregate.
     */
    @Override
    public BookingResponse accept(UUID actor, UUID id) {
        BookingId bookingId = mapper.toBookingId(id);
        Booking booking = load(bookingId);
        Instant now = clock.instant();
        booking.ensureCanBeAcceptedBy(actor, now);
        CarCalendar calendar = calendars.findById(booking.getListingId())
                .orElseThrow(() -> new CarNotBookableException(booking.getListingId()));
        calendar.reserveRequested(bookingId, booking.getPeriod());
        booking.accept(actor, now);
        calendars.save(calendar);
        return withHost(mapper.toResponse(bookings.save(booking)));
    }

    @Override
    public BookingResponse decline(UUID actor, UUID id, DeclineBookingRequest request) {
        Booking booking = load(mapper.toBookingId(id));
        booking.decline(actor, request.message(), clock.instant());
        return withHost(mapper.toResponse(bookings.save(booking)));
    }

    @Override
    public BookingResponse cancel(UUID actor, UUID id, CancelBookingRequest request) {
        Booking booking = load(mapper.toBookingId(id));
        booking.cancel(actor, request.reason(), request.message(), clock.instant(), today());
        return withHost(mapper.toResponse(bookings.save(booking)));
    }

    @Override
    public BookingResponse startTrip(UUID actor, UUID id) {
        Booking booking = load(mapper.toBookingId(id));
        booking.startTrip(actor, today(), tripInspections.isCheckInCompleted(id),
                booking.hasSecurityDeposit() && tripDeposits.isSecured(id));
        return withHost(mapper.toResponse(bookings.save(booking)));
    }

    @Override
    public BookingResponse complete(UUID actor, UUID id) {
        Booking booking = load(mapper.toBookingId(id));
        booking.complete(actor, today(), tripInspections.isCheckOutCompleted(id),
                tripInspections.odometerOf(id).orElse(null), clock.instant(), properties.sameDayReturn());
        return withHost(mapper.toResponse(bookings.save(booking)));
    }

    @Override
    public BookingResponse requestEarlyReturn(UUID actor, UUID id, RequestEarlyReturnRequest request) {
        Booking booking = load(mapper.toBookingId(id));
        booking.requestEarlyReturn(actor, request.returnDate(), request.message(), today(), clock.instant(),
                properties.sameDayReturn());
        return withHost(mapper.toResponse(bookings.save(booking)));
    }

    @Override
    public BookingResponse withdrawEarlyReturn(UUID actor, UUID id) {
        Booking booking = load(mapper.toBookingId(id));
        booking.withdrawEarlyReturn(actor, clock.instant());
        return withHost(mapper.toResponse(bookings.save(booking)));
    }

    /**
     * Changes only the booking. Its {@code EarlyReturnAccepted} event shortens the reservation on the car's calendar
     * ({@code BookingEventsListener}) and refunds the renter (Payments) afterwards.
     */
    @Override
    public BookingResponse acceptEarlyReturn(UUID actor, UUID id, AcceptEarlyReturnRequest request) {
        Booking booking = load(mapper.toBookingId(id));
        Money refund = Objects.isNull(request.refundAmount()) ? null
                : Money.of(request.refundAmount(), booking.getTotalPrice().currency());
        booking.acceptEarlyReturn(actor, refund, request.message(), today(), clock.instant());
        return withHost(mapper.toResponse(bookings.save(booking)));
    }

    @Override
    public BookingResponse declineEarlyReturn(UUID actor, UUID id, DeclineEarlyReturnRequest request) {
        Booking booking = load(mapper.toBookingId(id));
        booking.declineEarlyReturn(actor, request.message(), clock.instant());
        return withHost(mapper.toResponse(bookings.save(booking)));
    }

    @Transactional(readOnly = true)
    @Override
    public BookingResponse getBooking(UUID actor, UUID id) {
        Booking booking = load(mapper.toBookingId(id));
        booking.ensureVisibleTo(actor);
        return withHost(mapper.toResponse(booking, booking.getHostId().value().equals(actor)
                && overlapsAnotherRequest(booking, requestsOf(List.of(booking)))));
    }

    /**
     * The acting account's bookings, as renter or as host. For hosts, each request says whether another request
     * for the same car asks for some of the same days (accepting one declines the others).
     */
    @Transactional(readOnly = true)
    @Override
    public List<BookingResponse> bookingsOf(UUID actor, BookingRole role, String status) {
        BookingStatus wanted = parseStatus(status);
        List<Booking> result = (role == BookingRole.HOST
                ? bookings.findByHostId(mapper.toHostId(actor))
                : bookings.findByRenterId(mapper.toRenterId(actor))).stream()
                .filter(booking -> Objects.isNull(wanted) || booking.getStatus() == wanted)
                .toList();
        if (role != BookingRole.HOST) {
            return withHosts(result, mapper.toResponses(result));
        }
        Map<ListingId, List<Booking>> requests = requestsOf(result);
        return result.stream().map(booking -> mapper.toResponse(booking, overlapsAnotherRequest(booking, requests)))
                .toList();
    }

    /** Adds the host's first name and photo from Booking's copy of hosts' profiles (none yet: left empty). */
    private BookingResponse withHost(BookingResponse booking) {
        return tripHosts.findById(mapper.toHostId(booking.hostId()))
                .map(host -> booking.withHost(host.getFirstName(), host.getPhotoThumbnailUrl()))
                .orElse(booking);
    }

    /** {@link #withHost(BookingResponse)} for a renter's list, with one query for all hosts. */
    private List<BookingResponse> withHosts(List<Booking> found, List<BookingResponse> responses) {
        Map<HostId, TripHost> hosts = tripHosts.findAllByIdIn(found.stream().map(Booking::getHostId)
                        .distinct().toList()).stream()
                .collect(Collectors.toMap(TripHost::getId, host -> host));
        return responses.stream()
                .map(booking -> Optional.ofNullable(hosts.get(mapper.toHostId(booking.hostId())))
                        .map(host -> booking.withHost(host.getFirstName(), host.getPhotoThumbnailUrl()))
                        .orElse(booking))
                .toList();
    }

    /** The open requests of the cars of these bookings, by car. */
    private Map<ListingId, List<Booking>> requestsOf(List<Booking> forBookings) {
        return forBookings.stream()
                .filter(Booking::isRequest)
                .map(Booking::getListingId)
                .distinct()
                .collect(Collectors.toMap(listingId -> listingId,
                        listingId -> bookings.findByListingIdAndStatus(listingId, BookingStatus.REQUESTED)));
    }

    private static boolean overlapsAnotherRequest(Booking booking, Map<ListingId, List<Booking>> requests) {
        return booking.isRequest() && requests.getOrDefault(booking.getListingId(), List.of()).stream()
                .anyMatch(booking::overlaps);
    }

    private static BookingStatus parseStatus(String status) {
        if (Objects.isNull(status) || status.isBlank()) {
            return null;
        }
        return Arrays.stream(BookingStatus.values())
                .filter(value -> value.name().equalsIgnoreCase(status.strip()))
                .findFirst()
                .orElseThrow(() -> new BusinessRuleViolationException("Unknown booking status " + status));
    }

    /** The hold as Payments reports it, or {@code null} when the request names none. */
    private PaymentHold paymentHold(UUID authorizationId) {
        if (Objects.isNull(authorizationId)) {
            return null;
        }
        return paymentAuthorizations.authorizationOf(authorizationId)
                .map(hold -> new PaymentHold(hold.authorizationId(), mapper.toRenterId(hold.renterId()),
                        mapper.toListingId(hold.listingId()), new DateRange(hold.startDate(), hold.endDate()),
                        hold.amount(), hold.authorized(), hold.linkedBookingId(), hold.deliveryAirport(),
                        hold.deliveryLatitude(), hold.deliveryLongitude()))
                .orElseThrow(() -> new BusinessRuleViolationException(
                        "We couldn't find this payment. Please pay again."));
    }

    private Booking load(BookingId id) {
        return bookings.findById(id).orElseThrow(() -> new BookingNotFoundException(id));
    }

    private LocalDate today() {
        return LocalDate.now(clock.withZone(properties.zone()));
    }
}
