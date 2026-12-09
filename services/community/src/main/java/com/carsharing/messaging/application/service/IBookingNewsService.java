package com.carsharing.messaging.application.service;

import com.carsharing.messaging.application.dto.BookingNews;

/** Used by the Booking events listener: opens the pair's conversation if needed and posts the booking's notice. */
public interface IBookingNewsService {

    void record(BookingNews news);
}
