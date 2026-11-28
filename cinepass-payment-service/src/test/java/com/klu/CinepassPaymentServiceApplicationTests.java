package com.klu;

import com.klu.dto.PaymentProcessRequest;
import com.klu.dto.QuoteRequest;
import com.klu.entity.PaymentStatus;
import com.klu.entity.PaymentTransaction;
import com.klu.service.PaymentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
class CinepassPaymentServiceApplicationTests {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private PaymentService paymentService;

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setup() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    @Test
    void dynamicSeatTierAndPromoQuoteWork() throws Exception {
        QuoteRequest vipQuote = new QuoteRequest(200.0, "E5", "WEEKEND20");
        mockMvc.perform(post("/payments/quote")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(vipQuote)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.seatTier").value("VIP_RECLINER"))
                .andExpect(jsonPath("$.tierAdjustedPrice").value(300.0))
                .andExpect(jsonPath("$.discountAmount").value(60.0))
                .andExpect(jsonPath("$.finalAmount").value(240.0));
    }

    @Test
    void invalidPromoReturnsBadRequest() throws Exception {
        QuoteRequest invalidPromo = new QuoteRequest(200.0, "A1", "FAKECODE");
        mockMvc.perform(post("/payments/quote")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidPromo)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void paymentDigitalPassVerificationAndRefundFlowWork() throws Exception {
        PaymentProcessRequest req = new PaymentProcessRequest();
        req.setBookingId(501L);
        req.setUserId(1L);
        req.setShowId(1L);
        req.setSeatNumber("C4");
        req.setMovieTitle("Interstellar");
        req.setScreen("IMAX Screen 1");
        req.setBasePrice(200.0);
        req.setPromoCode("FIRST50");
        req.setPaymentMethod("UPI");

        PaymentTransaction txn = paymentService.processPayment(req);
        assertEquals(PaymentStatus.PAID, txn.getStatus());
        assertEquals(200.0, txn.getFinalAmount()); // 200 * 1.25 (Gold) - 50 = 200
        assertTrue(txn.getPassCode().startsWith("CP-1-C4-"));

        mockMvc.perform(get("/payments/passes/verify/" + txn.getPassCode()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(true))
                .andExpect(jsonPath("$.status").value("VALID"));

        mockMvc.perform(post("/payments/refund/501"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REFUNDED"));

        mockMvc.perform(get("/payments/passes/verify/" + txn.getPassCode()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(false))
                .andExpect(jsonPath("$.status").value("CANCELLED_REFUNDED"));
    }
}
