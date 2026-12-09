package com.carsharing.reviews.infrastructure.persistence;

import com.carsharing.reviews.domain.model.HostId;
import com.carsharing.reviews.domain.model.ListingId;
import com.carsharing.reviews.domain.model.RenterId;
import com.carsharing.reviews.domain.model.TripReview;
import com.carsharing.reviews.domain.repository.CarRatings;
import com.carsharing.reviews.domain.repository.RenterRatings;
import com.carsharing.reviews.domain.repository.ReviewRatings;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Tuple;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Root;
import lombok.RequiredArgsConstructor;

/**
 * Spring Data custom fragment behind {@link ReviewRatings}: one grouped query per rating over the shown reviews.
 * Soft-deleted rows are left out by the entity's {@code @SQLRestriction}; the indexes of V95 support the filters.
 * <p>
 * Registered for {@code TripReviewRepository} in {@code META-INF/spring.factories}: Spring Data only looks for fragment
 * implementations in the fragment interface's own (domain) package.
 */
@RequiredArgsConstructor
class ReviewRatingsImpl implements ReviewRatings {

    private final EntityManager entityManager;

    @Override
    public CarRatings carRatingsOf(ListingId listingId) {
        return carRatings("listingId", listingId);
    }

    @Override
    public CarRatings hostRatingsOf(HostId hostId) {
        return carRatings("hostId", hostId);
    }

    @Override
    public RenterRatings renterRatingsOf(RenterId renterId) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<Tuple> query = cb.createTupleQuery();
        Root<TripReview> review = query.from(TripReview.class);
        Path<Object> renterReview = review.get("renterReview");
        query.multiselect(cb.count(review), cb.avg(renterReview.get("rating")),
                        cb.avg(renterReview.get("communication")), cb.avg(renterReview.get("cleanliness")),
                        cb.avg(renterReview.get("rulesFollowed")))
                .where(cb.equal(review.get("renterId"), renterId), cb.isTrue(review.<Boolean>get("renterReviewShown")));
        Tuple row = entityManager.createQuery(query).getSingleResult();
        return new RenterRatings(row.get(0, Long.class), row.get(1, Double.class), row.get(2, Double.class),
                row.get(3, Double.class), row.get(4, Double.class));
    }

    private CarRatings carRatings(String attribute, Object id) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<Tuple> query = cb.createTupleQuery();
        Root<TripReview> review = query.from(TripReview.class);
        Path<Object> carReview = review.get("carReview");
        query.multiselect(cb.count(review), cb.avg(carReview.get("rating")), cb.avg(carReview.get("cleanliness")),
                        cb.avg(carReview.get("maintenance")), cb.avg(carReview.get("communication")),
                        cb.avg(carReview.get("convenience")), cb.avg(carReview.get("accuracy")))
                .where(cb.equal(review.get(attribute), id), cb.isTrue(review.<Boolean>get("carReviewShown")));
        Tuple row = entityManager.createQuery(query).getSingleResult();
        return new CarRatings(row.get(0, Long.class), row.get(1, Double.class), row.get(2, Double.class),
                row.get(3, Double.class), row.get(4, Double.class), row.get(5, Double.class),
                row.get(6, Double.class));
    }
}
