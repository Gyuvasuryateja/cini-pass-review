package com.klu.service;

import com.klu.dto.BookingRequest;
import com.klu.entity.Booking;
import com.klu.entity.BookingStatus;
import com.klu.entity.Seat;
import com.klu.entity.SeatStatus;
import com.klu.exception.ResourceNotFoundException;
import com.klu.exception.SeatAlreadyBookedException;
import com.klu.repo.BookingRepository;
import com.klu.repo.SeatRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class BookingService {

    private static final Logger log = LoggerFactory.getLogger(BookingService.class);
    private static final int DEFAULT_SEATS_PER_SHOW = 50;
    private static final double DEFAULT_TICKET_PRICE = 250.0;

    private final SeatRepository seatRepository;
    private final BookingRepository bookingRepository;
    private final RestClient restClient;

    public BookingService(
            SeatRepository seatRepository,
            BookingRepository bookingRepository,
            RestClient.Builder restClientBuilder) {
        this.seatRepository = seatRepository;
        this.bookingRepository = bookingRepository;
        this.restClient = restClientBuilder.build();
    }

    @Transactional
    public List<Seat> initializeSeatsForShow(Long showId, int totalSeats) {
        int count = totalSeats > 0 ? totalSeats : DEFAULT_SEATS_PER_SHOW;
        if (!seatRepository.existsByShowId(showId)) {
            int seatsPerRow = 10;
            int rows = (int) Math.ceil((double) count / seatsPerRow);
            int created = 0;
            for (int r = 0; r < rows && created < count; r++) {
                String rowLabel = String.valueOf((char) ('A' + r));
                for (int num = 1; num <= seatsPerRow && created < count; num++) {
                    seatRepository.save(new Seat(showId, rowLabel + num));
                    created++;
                }
            }
        }
        return seatRepository.findByShowIdOrderBySeatNumberAsc(showId);
    }

    @Transactional
    public List<Seat> getSeatsForShow(Long showId) {
        if (!seatRepository.existsByShowId(showId)) {
            ShowSummary show = fetchShowSummary(showId);
            int totalSeats = (show != null && show.totalSeats() != null) ? show.totalSeats() : DEFAULT_SEATS_PER_SHOW;
            return initializeSeatsForShow(showId, totalSeats);
        }
        return seatRepository.findByShowIdOrderBySeatNumberAsc(showId);
    }

    @Transactional
    public Booking bookTicket(BookingRequest request) {
        String seatNumber = request.getSeatNumber().trim().toUpperCase();
        ShowSummary show = fetchShowSummary(request.getShowId());

        if (!seatRepository.existsByShowId(request.getShowId())) {
            int totalSeats = (show != null && show.totalSeats() != null) ? show.totalSeats() : DEFAULT_SEATS_PER_SHOW;
            initializeSeatsForShow(request.getShowId(), totalSeats);
        }

        Seat seat = seatRepository.findByShowIdAndSeatNumber(request.getShowId(), seatNumber)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Seat " + seatNumber + " not found for show " + request.getShowId()));

        if (seat.getStatus() != SeatStatus.AVAILABLE) {
            throw new SeatAlreadyBookedException("Seat " + seatNumber + " is already booked");
        }

        seat.setStatus(SeatStatus.BOOKED);
        seatRepository.save(seat);

        double basePrice = (show != null && show.ticketPrice() != null) ? show.ticketPrice() : DEFAULT_TICKET_PRICE;
        String movieTitle = (show != null && show.movieId() != null) ? fetchMovieTitle(show.movieId()) : "Movie Show #" + request.getShowId();
        String screen = (show != null && show.screen() != null) ? show.screen() : "Main Screen";

        Booking booking = new Booking(request.getUserId(), request.getShowId(), seatNumber);
        booking.setMovieTitle(movieTitle);
        booking.setScreen(screen);
        booking.setBasePrice(basePrice);
        booking.setPromoCode(normalizePromo(request.getPromoCode()));
        booking.setPaymentMethod(
                (request.getPaymentMethod() == null || request.getPaymentMethod().isBlank())
                        ? "UPI"
                        : request.getPaymentMethod().trim().toUpperCase());

        booking = bookingRepository.save(booking);

        PaymentSummary payment = processPayment(booking);
        booking.setFinalAmount(payment.finalAmount());
        booking.setTransactionId(payment.transactionId());
        booking.setPassCode(payment.passCode());
        return bookingRepository.save(booking);
    }

    @Transactional
    public Booking cancelBooking(Long bookingId) {
        Booking booking = getBookingById(bookingId);
        if (booking.getStatus() == BookingStatus.CANCELLED) {
            throw new IllegalStateException("Booking " + bookingId + " is already cancelled");
        }

        booking.setStatus(BookingStatus.CANCELLED);
        bookingRepository.save(booking);

        seatRepository.findByShowIdAndSeatNumber(booking.getShowId(), booking.getSeatNumber())
                .ifPresent(seat -> {
                    seat.setStatus(SeatStatus.AVAILABLE);
                    seatRepository.save(seat);
                });

        triggerRefundInPaymentService(bookingId);
        return booking;
    }

    public List<Booking> getAllBookings() {
        return bookingRepository.findAll();
    }

    public Booking getBookingById(Long id) {
        return bookingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found with id: " + id));
    }

    public List<Booking> getBookingsByUser(Long userId) {
        return bookingRepository.findByUserIdOrderByBookingTimeDesc(userId);
    }

    private ShowSummary fetchShowSummary(Long showId) {
        try {
            Map<String, Object> body = restClient.get()
                    .uri("http://CINEPASS-SHOW-SERVICE/shows/{id}", showId)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
            if (body == null) {
                return null;
            }
            Long movieId = body.get("movieId") instanceof Number n ? n.longValue() : null;
            String screen = body.get("screen") != null ? body.get("screen").toString() : null;
            Integer totalSeats = body.get("totalSeats") instanceof Number n ? n.intValue() : null;
            Double ticketPrice = body.get("ticketPrice") instanceof Number n ? n.doubleValue() : null;
            return new ShowSummary(movieId, screen, totalSeats, ticketPrice);
        } catch (HttpClientErrorException.NotFound ex) {
            throw new ResourceNotFoundException("Show not found with id: " + showId);
        } catch (Exception ex) {
            log.warn("Show service unavailable for show {}: {}", showId, ex.getMessage());
            return null;
        }
    }

    private String fetchMovieTitle(Long movieId) {
        try {
            Map<String, Object> body = restClient.get()
                    .uri("http://CINEPASS-MOVIE-SERVICE/movies/{id}", movieId)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
            if (body != null && body.get("title") != null) {
                return body.get("title").toString();
            }
        } catch (Exception ex) {
            log.warn("Movie title lookup skipped for movie {}: {}", movieId, ex.getMessage());
        }
        return "Movie #" + movieId;
    }

    private PaymentSummary processPayment(Booking booking) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("bookingId", booking.getId());
        payload.put("userId", booking.getUserId());
        payload.put("showId", booking.getShowId());
        payload.put("seatNumber", booking.getSeatNumber());
        payload.put("movieTitle", booking.getMovieTitle());
        payload.put("screen", booking.getScreen());
        payload.put("basePrice", booking.getBasePrice());
        payload.put("promoCode", booking.getPromoCode());
        payload.put("paymentMethod", booking.getPaymentMethod());

        try {
            Map<String, Object> body = restClient.post()
                    .uri("http://CINEPASS-PAYMENT-SERVICE/payments/process")
                    .body(payload)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
            if (body != null) {
                double finalAmount = body.get("finalAmount") instanceof Number n
                        ? n.doubleValue()
                        : booking.getBasePrice();
                String txnId = body.get("transactionId") != null
                        ? body.get("transactionId").toString()
                        : generateFallbackId("TXN");
                String passCode = body.get("passCode") != null
                        ? body.get("passCode").toString()
                        : generateFallbackId("CP");
                return new PaymentSummary(finalAmount, txnId, passCode);
            }
        } catch (HttpClientErrorException.BadRequest ex) {
            throw new IllegalArgumentException("Payment rejected: " + ex.getResponseBodyAsString());
        } catch (Exception ex) {
            log.warn("Payment service unavailable for booking {}: {}", booking.getId(), ex.getMessage());
        }

        double fallbackAmount = calculateFallbackTierPrice(booking.getBasePrice(), booking.getSeatNumber());
        return new PaymentSummary(fallbackAmount, generateFallbackId("TXN"), generateFallbackId("CP"));
    }

    private void triggerRefundInPaymentService(Long bookingId) {
        try {
            restClient.post()
                    .uri("http://CINEPASS-PAYMENT-SERVICE/payments/refund/{bookingId}", bookingId)
                    .retrieve()
                    .toBodilessEntity();
        } catch (Exception ex) {
            log.warn("Refund sync deferred for booking {}: {}", bookingId, ex.getMessage());
        }
    }

    private double calculateFallbackTierPrice(double basePrice, String seatNumber) {
        if (seatNumber != null && !seatNumber.isEmpty()) {
            char row = Character.toUpperCase(seatNumber.charAt(0));
            if (row == 'E') {
                return Math.round(basePrice * 1.5 * 100.0) / 100.0;
            }
            if (row == 'C' || row == 'D') {
                return Math.round(basePrice * 1.25 * 100.0) / 100.0;
            }
        }
        return basePrice;
    }

    private String normalizePromo(String promoCode) {
        return (promoCode == null || promoCode.isBlank()) ? null : promoCode.trim().toUpperCase();
    }

    private String generateFallbackId(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    private record ShowSummary(Long movieId, String screen, Integer totalSeats, Double ticketPrice) {}

    private record PaymentSummary(Double finalAmount, String transactionId, String passCode) {}
}
