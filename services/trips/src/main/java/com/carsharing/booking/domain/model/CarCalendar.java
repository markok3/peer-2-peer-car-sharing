package com.carsharing.booking.domain.model;

import com.carsharing.shared.domain.BaseAggregateRoot;
import com.carsharing.booking.events.DatesBlocked;
import com.carsharing.booking.events.DatesUnblocked;
import com.carsharing.shared.domain.BusinessRuleViolationException;
import com.carsharing.shared.domain.ForbiddenOperationException;
import com.carsharing.shared.domain.DateRange;
import com.carsharing.shared.domain.Guard;
import com.carsharing.shared.domain.Money;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.envers.AuditTable;
import org.hibernate.envers.Audited;
import org.hibernate.envers.NotAudited;
import org.hibernate.type.SqlTypes;

/**
 * Aggregate root: the reservation calendar of one listed car. All reservations of a car live here,
 * so "no two bookings overlap" is checked and enforced in a single transaction (with optimistic locking).
 * <p>
 * Booking's local copy of what it needs from Listing (host, daily price, bookable, booking terms, car summary,
 * delivery) is
 * kept up to date from Listing events. The host's terms (notice, trip lengths) are checked here, on the server.
 * <p>
 * Also the persisted model (table {@code booking.car_calendars}). Its id is the
 * listing's id. The {@link Reservation} and {@link CalendarBlock} entities inside it are saved and loaded with it.
 */
@Entity
@Table(name = "car_calendars", schema = "booking")
@Audited
@AuditTable(value = "car_calendars_aud", schema = "booking")
@SQLDelete(sql = "UPDATE booking.car_calendars SET deleted = true, deleted_at = now() WHERE listing_id = ? AND version = ?")
@SQLRestriction("deleted = false")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for JPA only
public class CarCalendar extends BaseAggregateRoot {

    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "listing_id"))
    private ListingId listingId;

    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "host_id"))
    private HostId hostId;

    @Embedded
    @AttributeOverride(name = "amount", column = @Column(name = "daily_price_amount"))
    @AttributeOverride(name = "currency", column = @Column(name = "daily_price_currency"))
    private Money dailyPrice;

    private boolean bookable;

    /** {@code null} for calendars opened before Listing sent its terms: {@link BookingTerms#standard()} applies. */
    @Embedded
    private BookingTerms terms;

    /** {@code null} for calendars opened before Listing sent the car's summary. */
    @Embedded
    private CarSummary carSummary;

    /** The host's delivery to addresses (delivery v1); {@code null} when the car is not delivered to addresses. */
    @Embedded
    @AttributeOverride(name = "radiusKm", column = @Column(name = "delivery_radius_km"))
    @AttributeOverride(name = "baseFee.amount", column = @Column(name = "delivery_base_fee_amount"))
    @AttributeOverride(name = "baseFee.currency", column = @Column(name = "delivery_base_fee_currency"))
    @AttributeOverride(name = "feePerKm.amount", column = @Column(name = "delivery_fee_per_km_amount"))
    @AttributeOverride(name = "feePerKm.currency", column = @Column(name = "delivery_fee_per_km_currency"))
    @AttributeOverride(name = "freeFromDays", column = @Column(name = "delivery_free_from_days"))
    private DeliveryTerms deliveryTerms;

    /** Airports the host hands the car over at (delivery v1); {@code null} or empty for none. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "airport_deliveries", columnDefinition = "jsonb")
    private List<AirportTerms> airportDeliveries;

    /** What renters leave on their card during a trip (security deposit v1); {@code null} for none. */
    @Embedded
    @AttributeOverride(name = "amount", column = @Column(name = "security_deposit_amount"))
    @AttributeOverride(name = "currency", column = @Column(name = "security_deposit_currency"))
    private Money securityDeposit;

    /** How far renters may drive (extra mileage v1); {@code null} for unlimited kilometres. */
    @Embedded
    @AttributeOverride(name = "dailyLimitKm", column = @Column(name = "mileage_daily_limit_km"))
    @AttributeOverride(name = "extraKmFee.amount", column = @Column(name = "mileage_extra_km_fee_amount"))
    @AttributeOverride(name = "extraKmFee.currency", column = @Column(name = "mileage_extra_km_fee_currency"))
    private MileageTerms mileageTerms;

    /**
     * Reservations are never removed: released ones are kept with {@code active = false}.
     * Each reservation writes its own {@code listing_id}, so the join column is read-only here. The collection is not
     * audited on the calendar; every reservation row has its own history in {@code calendar_reservations_aud}.
     * <p>
     * Bounded (context map decisions v1, review v3 D5): the calendar loads only reservations that have not ended (with
     * two days' margin for time zones). The no-overlap rule only looks forward (no trip starts in the past), so past
     * reservations stay in the table and their history but are no longer part of the aggregate, and it does not grow
     * with every trip the car ever had. Past trips are read from {@code Booking}, never from here.
     */
    @OneToMany(cascade = {CascadeType.PERSIST, CascadeType.MERGE}, fetch = FetchType.EAGER)
    @JoinColumn(name = "listing_id", insertable = false, updatable = false)
    @SQLRestriction("end_date >= current_date - 2")
    @OrderBy("period.startDate")
    @NotAudited
    private List<Reservation> reservations;

    /**
     * Days the host blocked. Never removed: unblocked ones are kept with {@code active = false}. A set (not a list),
     * because Hibernate loads only one eager list per entity; every block row has its own history.
     * <p>
     * Bounded like the reservations, with a longer look back: blocks that ended in the last 760 days (25 months) stay
     * loaded, because the host's performance (at most 24 months, {@link #bookableDaysWithin}) and the host calendar
     * count past blocked days. Older ones stay in the table only.
     */
    @OneToMany(cascade = {CascadeType.PERSIST, CascadeType.MERGE}, fetch = FetchType.EAGER)
    @JoinColumn(name = "listing_id", insertable = false, updatable = false)
    @SQLRestriction("end_date >= current_date - 760")
    @NotAudited
    private Set<CalendarBlock> blocks;

    private CarCalendar(ListingId listingId, HostId hostId, Money dailyPrice, BookingTerms terms,
                        CarSummary carSummary) {
        this.listingId = Guard.notNull(listingId, "listingId");
        this.hostId = Guard.notNull(hostId, "hostId");
        this.dailyPrice = Guard.notNull(dailyPrice, "dailyPrice");
        this.terms = Guard.notNull(terms, "terms");
        this.carSummary = carSummary;
        this.bookable = true;
        this.reservations = new ArrayList<>();
        this.blocks = new LinkedHashSet<>();
    }

    public static CarCalendar open(ListingId listingId, HostId hostId, Money dailyPrice, BookingTerms terms,
                                   CarSummary carSummary) {
        return new CarCalendar(listingId, hostId, dailyPrice, terms, carSummary);
    }

    /**
     * The car was listed again: it can be booked at the given price and terms.
     */
    public void reopen(HostId host, Money price, BookingTerms newTerms, CarSummary newSummary) {
        this.hostId = Guard.notNull(host, "hostId");
        this.dailyPrice = Guard.notNull(price, "dailyPrice");
        this.terms = Guard.notNull(newTerms, "terms");
        this.carSummary = newSummary;
        this.bookable = true;
    }

    /** The host changed how they deliver the car (delivery v1). */
    public void changeDelivery(DeliveryTerms addressDelivery, List<AirportTerms> airports) {
        this.deliveryTerms = addressDelivery;
        this.airportDeliveries = List.copyOf(Objects.requireNonNullElse(airports, List.of()));
    }

    /** The host changed the security deposit (security deposit v1): new bookings take it. */
    public void changeSecurityDeposit(Money deposit) {
        this.securityDeposit = deposit;
    }

    /** The host changed how far renters may drive (extra mileage v1): new bookings take it. */
    public void changeMileageTerms(MileageTerms terms) {
        this.mileageTerms = terms;
    }

    public List<AirportTerms> getAirportDeliveries() {
        return Objects.isNull(airportDeliveries) ? List.of() : List.copyOf(airportDeliveries);
    }

    /**
     * Where and for how much the host delivers the car for this trip (delivery v1). An airport must be one the host
     * hands over at; an address must be within the host's radius of the car's pick-up spot (straight line), and its
     * fee counts every started kilometre. Throws when the host doesn't deliver there.
     */
    public Delivery quoteDelivery(DeliveryPoint point, DateRange period) {
        Guard.notNull(point, "delivery");
        Guard.notNull(period, "period");
        if (point.isAirport()) {
            return getAirportDeliveries().stream()
                    .filter(airport -> airport.code().equals(point.airportCode()))
                    .findFirst()
                    .map(Delivery::atAirport)
                    .orElseThrow(() -> new BusinessRuleViolationException(
                            "The host doesn't hand this car over at that airport"));
        }
        if (Objects.isNull(deliveryTerms)) {
            throw new BusinessRuleViolationException("The host doesn't deliver this car to addresses");
        }
        if (Objects.isNull(carSummary) || !carSummary.hasPickupPoint()) {
            throw new BusinessRuleViolationException("This car can't be delivered yet");
        }
        double km = Delivery.distanceKm(carSummary.pickupLatitude(), carSummary.pickupLongitude(), point.latitude(),
                point.longitude());
        int chargedKm = (int) Math.max(1, Math.ceil(km));
        if (!deliveryTerms.covers(km)) {
            throw new BusinessRuleViolationException("The host delivers up to %d km from the car; this address is %d km away"
                    .formatted(deliveryTerms.radiusKm(), chargedKm));
        }
        return Delivery.toAddress(point, chargedKm, deliveryTerms.feeFor(chargedKm, period));
    }

    public void changeBookingTerms(BookingTerms newTerms) {
        this.terms = Guard.notNull(newTerms, "terms");
    }

    public void changeSummary(CarSummary newSummary) {
        this.carSummary = newSummary;
    }

    /** The host's terms; the standard ones for calendars opened before Listing sent them. */
    public BookingTerms getTerms() {
        return Objects.requireNonNullElse(terms, BookingTerms.standard());
    }

    /** Ownership is a business rule here: only the car's host sees and changes its calendar. */
    public boolean isHostedBy(HostId actor) {
        return hostId.equals(actor);
    }

    public void ensureHostedBy(HostId actor) {
        if (!isHostedBy(actor)) {
            throw new ForbiddenOperationException("Only the car's host can see and change its calendar");
        }
    }

    /**
     * The host blocks days (they use the car, it is at the garage): nobody can book or request them. Not in the
     * past, and not over a confirmed trip (the host cancels that first). Open requests for these days are declined
     * afterwards ({@link DatesBlocked}).
     */
    public void block(BlockId blockId, DateRange period, String note, LocalDate today) {
        if (period.startDate().isBefore(today)) {
            throw new BusinessRuleViolationException("Days in the past can't be blocked");
        }
        reservations.stream()
                .filter(reservation -> reservation.blocks(period))
                .findFirst()
                .ifPresent(reservation -> {
                    throw new BusinessRuleViolationException(
                            "The car is booked from %s to %s; those days can't be blocked"
                                    .formatted(reservation.getPeriod().startDate(), reservation.getPeriod().endDate()));
                });
        blocks.add(CalendarBlock.of(blockId, listingId, period, note));
        registerEvent(DatesBlocked.of(listingId.value(), blockId.value(), period.startDate(), period.endDate()));
    }

    /** The host frees blocked days again. Does nothing for an unknown or already removed block. */
    public void unblock(BlockId blockId) {
        blocks.stream()
                .filter(block -> block.getId().equals(blockId) && block.isActive())
                .findFirst()
                .ifPresent(block -> {
                    block.remove();
                    registerEvent(DatesUnblocked.of(listingId.value(), blockId.value(),
                            block.getPeriod().startDate(), block.getPeriod().endDate()));
                });
    }

    /** The day the car's calendar opened (the car was first listed); {@code null} before it was first saved. */
    public LocalDate openedOn() {
        return Objects.isNull(getCreatedAt()) ? null : getCreatedAt().toLocalDate();
    }

    /**
     * Days in {@code range} the car could be booked: from the day its calendar opened, minus days the host blocked
     * (active blocks). Paused periods are not known here (no history of closing), so they count as bookable.
     */
    public long bookableDaysWithin(DateRange range) {
        LocalDate opened = Objects.requireNonNullElse(openedOn(), range.startDate());
        LocalDate from = opened.isAfter(range.startDate()) ? opened : range.startDate();
        if (!from.isBefore(range.endDate())) {
            return 0;
        }
        DateRange open = DateRange.of(from, range.endDate());
        long blocked = from.datesUntil(range.endDate())
                .filter(day -> blocks.stream().anyMatch(block -> block.blocks(DateRange.of(day, day.plusDays(1)))))
                .count();
        return open.days() - blocked;
    }

    /** The host's active blocks that touch the window, by start day. */
    public List<CalendarBlock> activeBlocks(DateRange window) {
        return blocks.stream()
                .filter(block -> block.blocks(window))
                .sorted(Comparator.comparing(block -> block.getPeriod().startDate()))
                .toList();
    }

    /**
     * The car was delisted: no new reservations. Existing ones stay.
     */
    public void close() {
        this.bookable = false;
    }

    public void changeDailyPrice(Money price) {
        this.dailyPrice = Guard.notNull(price, "dailyPrice");
    }

    public boolean isAvailable(DateRange period) {
        return bookable && heldPeriods().noneMatch(held -> held.overlaps(period));
    }

    /**
     * Throws when the period cannot be booked: the car must be bookable, the trip must start once the host's notice
     * has passed, last between the shortest and the longest trip, and no active reservation may overlap it.
     *
     * @param now           the moment the renter books
     * @param zone          the time zone the trip's days are counted in
     * @param sameDayAllowed development setting: ignore the host's notice, so a trip can start today
     */
    public void ensureBookable(DateRange period, Instant now, ZoneId zone, boolean sameDayAllowed) {
        if (!bookable) {
            throw new BusinessRuleViolationException("This car is not available for booking");
        }
        BookingTerms rules = getTerms();
        long noticeHours = sameDayAllowed ? 0 : rules.advanceNoticeHours();
        LocalDate earliestStart = LocalDate.ofInstant(now.plusSeconds(noticeHours * 3600), zone);
        if (period.startDate().isBefore(earliestStart)) {
            throw new BusinessRuleViolationException("The host needs %s notice; the earliest pick-up day is %s"
                    .formatted(noticeLabel(rules.advanceNoticeHours()), earliestStart));
        }
        if (period.days() < rules.minTripDays()) {
            throw new BusinessRuleViolationException("Trips with this car last at least %s"
                    .formatted(daysLabel(rules.minTripDays())));
        }
        if (period.days() > rules.maxTripDays()) {
            throw new BusinessRuleViolationException("Trips with this car last at most %s"
                    .formatted(daysLabel(rules.maxTripDays())));
        }
        ensureFree(period);
    }

    /**
     * Holds the period for a booking and returns its total price (daily price × days).
     */
    public Money reserve(BookingId bookingId, DateRange period, Instant now, ZoneId zone, boolean sameDayAllowed) {
        ensureBookable(period, now, zone, sameDayAllowed);
        reservations.add(Reservation.hold(listingId, bookingId, period));
        return priceOf(period);
    }

    /**
     * Holds the period for a request the host accepts. The notice and trip lengths were checked when the renter sent
     * it; only the dates must still be free.
     */
    public void reserveRequested(BookingId bookingId, DateRange period) {
        if (!bookable) {
            throw new BusinessRuleViolationException("This car is not available for booking");
        }
        ensureFree(period);
        reservations.add(Reservation.hold(listingId, bookingId, period));
    }

    private void ensureFree(DateRange period) {
        if (reservations.stream().anyMatch(reservation -> reservation.blocks(period))) {
            throw new BusinessRuleViolationException("The car is already booked for some of these dates");
        }
        if (blocks.stream().anyMatch(block -> block.blocks(period))) {
            throw new BusinessRuleViolationException("The host has blocked some of these dates");
        }
    }

    /** Daily price × days, at today's price. */
    public Money priceOf(DateRange period) {
        return dailyPrice.times(period.days());
    }

    private static String noticeLabel(long hours) {
        if (hours % 24 == 0 && hours > 0) {
            return daysLabel((int) (hours / 24));
        }
        return hours == 1 ? "1 hour" : hours + " hours";
    }

    private static String daysLabel(int days) {
        return days == 1 ? "1 day" : days + " days";
    }

    /**
     * The periods between {@code from} and {@code to} the car cannot be picked up in, merged where they touch or
     * overlap, for greying out days on the car page. Each period's end is a return day: the car is free again from
     * that day. Says nothing about who holds the dates.
     */
    public List<DateRange> unavailablePeriods(LocalDate from, LocalDate to) {
        DateRange window = DateRange.of(from, to);
        List<DateRange> taken = heldPeriods()
                .filter(period -> period.overlaps(window))
                .sorted(Comparator.comparing(DateRange::startDate))
                .toList();
        List<DateRange> merged = new ArrayList<>();
        for (DateRange period : taken) {
            int last = merged.size() - 1;
            if (last >= 0 && !period.startDate().isAfter(merged.get(last).endDate())) {
                DateRange previous = merged.get(last);
                LocalDate end = period.endDate().isAfter(previous.endDate()) ? period.endDate() : previous.endDate();
                merged.set(last, DateRange.of(previous.startDate(), end));
            } else {
                merged.add(period);
            }
        }
        return merged;
    }

    /** The periods held by active reservations and active blocks. */
    private Stream<DateRange> heldPeriods() {
        return Stream.concat(
                reservations.stream().filter(Reservation::isActive).map(Reservation::getPeriod),
                blocks.stream().filter(CalendarBlock::isActive).map(CalendarBlock::getPeriod));
    }

    /**
     * Frees the dates held by a booking. Idempotent.
     */
    public void release(BookingId bookingId) {
        reservations.stream()
                .filter(reservation -> reservation.getBookingId().equals(bookingId))
                .forEach(Reservation::release);
    }

    /**
     * A trip ends early (the host accepted the renter's early return): its reservation now ends on
     * {@code returnDate}, so the days after it can be booked again. Idempotent.
     */
    public void shortenReservation(BookingId bookingId, LocalDate returnDate) {
        Guard.notNull(returnDate, "returnDate");
        reservations.stream()
                .filter(reservation -> reservation.getBookingId().equals(bookingId) && reservation.isActive())
                .forEach(reservation -> reservation.shortenTo(returnDate));
    }

    @Override
    public ListingId getId() {
        return listingId;
    }

    /** The reservations that have not ended; past ones are not part of the aggregate (see the field). */
    public List<Reservation> getReservations() {
        return List.copyOf(reservations);
    }
}
