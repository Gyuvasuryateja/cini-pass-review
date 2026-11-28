package com.klu.dto;

public record QuoteResponse(
        String seatNumber,
        String seatTier,
        Double basePrice,
        Double tierMultiplier,
        Double tierAdjustedPrice,
        String promoCode,
        Double discountAmount,
        Double finalAmount
) {}
