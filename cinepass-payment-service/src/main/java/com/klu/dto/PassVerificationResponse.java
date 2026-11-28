package com.klu.dto;

public record PassVerificationResponse(
        boolean valid,
        String passCode,
        String status,
        Long bookingId,
        Long showId,
        String movieTitle,
        String screen,
        String seatNumber,
        String seatTier,
        Double finalAmount,
        String qrPayload
) {}
