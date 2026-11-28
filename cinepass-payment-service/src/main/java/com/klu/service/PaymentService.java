package com.klu.service;

import com.klu.dto.PassVerificationResponse;
import com.klu.dto.PaymentProcessRequest;
import com.klu.dto.QuoteRequest;
import com.klu.dto.QuoteResponse;
import com.klu.entity.PaymentStatus;
import com.klu.entity.PaymentTransaction;
import com.klu.entity.PromoCode;
import com.klu.exception.InvalidPromoException;
import com.klu.exception.ResourceNotFoundException;
import com.klu.repo.PaymentRepository;
import com.klu.repo.PromoCodeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

@Service
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final PromoCodeRepository promoCodeRepository;

    public PaymentService(PaymentRepository paymentRepository, PromoCodeRepository promoCodeRepository) {
        this.paymentRepository = paymentRepository;
        this.promoCodeRepository = promoCodeRepository;
    }

    public List<PromoCode> getActivePromos() {
        return promoCodeRepository.findByActiveTrue();
    }

    public QuoteResponse calculateQuote(QuoteRequest request) {
        String seat = request.getSeatNumber().trim().toUpperCase();
        SeatTierInfo tier = resolveSeatTier(seat);
        double tierAdjusted = round2(request.getBasePrice() * tier.multiplier());

        String normalizedPromo = null;
        double discount = 0.0;
        if (request.getPromoCode() != null && !request.getPromoCode().isBlank()) {
            normalizedPromo = request.getPromoCode().trim().toUpperCase();
            PromoCode promo = promoCodeRepository.findByCodeIgnoreCase(normalizedPromo)
                    .filter(PromoCode::isActive)
                    .orElseThrow(() -> new InvalidPromoException("Invalid or inactive promo code: " + request.getPromoCode()));
            discount = calculateDiscount(tierAdjusted, promo);
        }

        double finalAmount = round2(Math.max(1.0, tierAdjusted - discount));
        return new QuoteResponse(
                seat,
                tier.name(),
                round2(request.getBasePrice()),
                tier.multiplier(),
                tierAdjusted,
                normalizedPromo,
                discount,
                finalAmount
        );
    }

    @Transactional
    public PaymentTransaction processPayment(PaymentProcessRequest request) {
        var existing = paymentRepository.findByBookingId(request.getBookingId());
        if (existing.isPresent()) {
            return existing.get();
        }

        QuoteResponse quote = calculateQuote(
                new QuoteRequest(request.getBasePrice(), request.getSeatNumber(), request.getPromoCode()));

        String transactionId = "TXN-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase();
        String passCode = "CP-" + request.getShowId() + "-" + quote.seatNumber() + "-"
                + UUID.randomUUID().toString().substring(0, 6).toUpperCase();

        PaymentTransaction txn = new PaymentTransaction();
        txn.setBookingId(request.getBookingId());
        txn.setUserId(request.getUserId());
        txn.setShowId(request.getShowId());
        txn.setSeatNumber(quote.seatNumber());
        txn.setSeatTier(quote.seatTier());
        txn.setMovieTitle(request.getMovieTitle() != null ? request.getMovieTitle() : "CinePass Movie");
        txn.setScreen(request.getScreen() != null ? request.getScreen() : "Main Screen");
        txn.setBasePrice(quote.basePrice());
        txn.setTierMultiplier(quote.tierMultiplier());
        txn.setTierAdjustedPrice(quote.tierAdjustedPrice());
        txn.setDiscountAmount(quote.discountAmount());
        txn.setFinalAmount(quote.finalAmount());
        txn.setPromoCode(quote.promoCode());
        txn.setPaymentMethod(
                (request.getPaymentMethod() == null || request.getPaymentMethod().isBlank())
                        ? "UPI"
                        : request.getPaymentMethod().trim().toUpperCase());
        txn.setTransactionId(transactionId);
        txn.setPassCode(passCode);
        txn.setQrPayload(buildSignedQrPayload(passCode, request.getBookingId(), request.getShowId(), quote.seatNumber()));
        txn.setStatus(PaymentStatus.PAID);
        txn.setCreatedAt(LocalDateTime.now());

        return paymentRepository.save(txn);
    }

    @Transactional
    public PaymentTransaction refundPayment(Long bookingId) {
        PaymentTransaction txn = paymentRepository.findByBookingId(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found for booking id: " + bookingId));
        if (txn.getStatus() == PaymentStatus.REFUNDED) {
            return txn;
        }
        txn.setStatus(PaymentStatus.REFUNDED);
        txn.setRefundedAt(LocalDateTime.now());
        return paymentRepository.save(txn);
    }

    public PaymentTransaction getByBookingId(Long bookingId) {
        return paymentRepository.findByBookingId(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found for booking id: " + bookingId));
    }

    public List<PaymentTransaction> getByUserId(Long userId) {
        return paymentRepository.findByUserIdOrderByCreatedAtDesc(userId);
    }

    public PassVerificationResponse verifyPass(String passCode) {
        var optionalTxn = paymentRepository.findByPassCode(passCode.trim().toUpperCase());
        if (optionalTxn.isEmpty()) {
            return new PassVerificationResponse(
                    false, passCode, "INVALID", null, null, null, null, null, null, null, null);
        }
        PaymentTransaction txn = optionalTxn.get();
        boolean valid = txn.getStatus() == PaymentStatus.PAID;
        return new PassVerificationResponse(
                valid,
                txn.getPassCode(),
                valid ? "VALID" : "CANCELLED_REFUNDED",
                txn.getBookingId(),
                txn.getShowId(),
                txn.getMovieTitle(),
                txn.getScreen(),
                txn.getSeatNumber(),
                txn.getSeatTier(),
                txn.getFinalAmount(),
                txn.getQrPayload()
        );
    }

    private SeatTierInfo resolveSeatTier(String seatNumber) {
        char row = seatNumber.isEmpty() ? 'A' : Character.toUpperCase(seatNumber.charAt(0));
        if (row == 'E' || row >= 'F') {
            return new SeatTierInfo("VIP_RECLINER", 1.5);
        }
        if (row == 'C' || row == 'D') {
            return new SeatTierInfo("GOLD", 1.25);
        }
        return new SeatTierInfo("SILVER", 1.0);
    }

    private double calculateDiscount(double amount, PromoCode promo) {
        if ("PERCENT".equalsIgnoreCase(promo.getDiscountType())) {
            return round2(amount * (promo.getDiscountValue() / 100.0));
        }
        return round2(Math.min(amount - 1.0, promo.getDiscountValue()));
    }

    private String buildSignedQrPayload(String passCode, Long bookingId, Long showId, String seatNumber) {
        String raw = passCode + "|" + bookingId + "|" + showId + "|" + seatNumber;
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(raw.getBytes(StandardCharsets.UTF_8));
            String sig = HexFormat.of().formatHex(hash).substring(0, 12).toUpperCase();
            return "CINEPASS://VERIFY/" + passCode + "?b=" + bookingId + "&s=" + showId + "&seat=" + seatNumber + "&sig=" + sig;
        } catch (NoSuchAlgorithmException e) {
            return "CINEPASS://VERIFY/" + passCode;
        }
    }

    private double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    private record SeatTierInfo(String name, double multiplier) {}
}
