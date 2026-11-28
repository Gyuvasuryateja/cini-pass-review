package com.klu.controller;

import com.klu.dto.PassVerificationResponse;
import com.klu.dto.PaymentProcessRequest;
import com.klu.dto.QuoteRequest;
import com.klu.dto.QuoteResponse;
import com.klu.entity.PaymentTransaction;
import com.klu.entity.PromoCode;
import com.klu.service.PaymentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/payments")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @GetMapping("/promos")
    public List<PromoCode> getActivePromos() {
        return paymentService.getActivePromos();
    }

    @PostMapping("/quote")
    public QuoteResponse getPriceQuote(@Valid @RequestBody QuoteRequest request) {
        return paymentService.calculateQuote(request);
    }

    @PostMapping("/process")
    public ResponseEntity<PaymentTransaction> processPayment(@Valid @RequestBody PaymentProcessRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(paymentService.processPayment(request));
    }

    @PostMapping("/refund/{bookingId}")
    public PaymentTransaction refundPayment(@PathVariable Long bookingId) {
        return paymentService.refundPayment(bookingId);
    }

    @GetMapping("/booking/{bookingId}")
    public PaymentTransaction getPaymentByBooking(@PathVariable Long bookingId) {
        return paymentService.getByBookingId(bookingId);
    }

    @GetMapping("/user/{userId}")
    public List<PaymentTransaction> getPaymentsByUser(@PathVariable Long userId) {
        return paymentService.getByUserId(userId);
    }

    @GetMapping("/passes/verify/{passCode}")
    public PassVerificationResponse verifyDigitalPass(@PathVariable String passCode) {
        return paymentService.verifyPass(passCode);
    }
}
