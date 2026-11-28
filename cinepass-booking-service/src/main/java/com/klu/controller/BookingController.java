package com.klu.controller;

import com.klu.dto.BookingRequest;
import com.klu.entity.Booking;
import com.klu.entity.Seat;
import com.klu.service.BookingService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/bookings")
public class BookingController {

    private final BookingService bookingService;

    public BookingController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @PostMapping
    public ResponseEntity<Booking> bookTicket(@Valid @RequestBody BookingRequest request) {
        Booking booking = bookingService.bookTicket(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(booking);
    }

    @GetMapping
    public List<Booking> getAllBookings() {
        return bookingService.getAllBookings();
    }

    @GetMapping("/{id}")
    public Booking getBookingById(@PathVariable Long id) {
        return bookingService.getBookingById(id);
    }

    @GetMapping("/user/{userId}")
    public List<Booking> getBookingsByUser(@PathVariable Long userId) {
        return bookingService.getBookingsByUser(userId);
    }

    @GetMapping("/show/{showId}/seats")
    public List<Seat> getSeatsForShow(@PathVariable Long showId) {
        return bookingService.getSeatsForShow(showId);
    }

    @PostMapping("/shows/{showId}/seats/init")
    public ResponseEntity<List<Seat>> initSeatsForShow(
            @PathVariable Long showId,
            @RequestParam(defaultValue = "50") int totalSeats) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(bookingService.initializeSeatsForShow(showId, totalSeats));
    }

    @PutMapping("/{id}/cancel")
    public Booking cancelBooking(@PathVariable Long id) {
        return bookingService.cancelBooking(id);
    }
}
