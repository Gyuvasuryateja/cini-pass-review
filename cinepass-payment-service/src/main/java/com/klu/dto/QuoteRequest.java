package com.klu.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public class QuoteRequest {

    @NotNull(message = "Base price is required")
    @Positive(message = "Base price must be positive")
    private Double basePrice;

    @NotBlank(message = "Seat number is required")
    private String seatNumber;

    private String promoCode;

    public QuoteRequest() {
    }

    public QuoteRequest(Double basePrice, String seatNumber, String promoCode) {
        this.basePrice = basePrice;
        this.seatNumber = seatNumber;
        this.promoCode = promoCode;
    }

    public Double getBasePrice() { return basePrice; }
    public void setBasePrice(Double basePrice) { this.basePrice = basePrice; }
    public String getSeatNumber() { return seatNumber; }
    public void setSeatNumber(String seatNumber) { this.seatNumber = seatNumber; }
    public String getPromoCode() { return promoCode; }
    public void setPromoCode(String promoCode) { this.promoCode = promoCode; }
}
