package cl.pedidos360.pedidos;

import java.math.BigDecimal;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WebpayCheckoutTest {
    private final UUID id = UUID.randomUUID();
    private final WebpayCheckout checkout = new WebpayCheckout(id, "owner", "hash", "P360test", 11990,
            "https://frontend.example", "{}");

    @Test
    void matchesTheQuotedOrderAndAmountBeforeAcceptingPayment() {
        assertTrue(WebpayCheckoutService.verified(result("P360test", id, 11990, 0), checkout));
        assertFalse(WebpayCheckoutService.verified(result("P360test", id, 11991, 0), checkout));
        assertFalse(WebpayCheckoutService.verified(result("P360other", id, 11990, 0), checkout));
        assertFalse(WebpayCheckoutService.verified(result("P360test", UUID.randomUUID(), 11990, 0), checkout));
    }

    @Test
    void verifiesProviderApprovalAndKeepsTheFormOnTheOfficialSandbox() {
        assertTrue(WebpayCheckoutService.approved(result("P360test", id, 11990, 0)));
        assertFalse(WebpayCheckoutService.approved(result("P360test", id, 11990, -1)));
        assertTrue(WebpayClient.safeFormUrl("https://webpay3gint.transbank.cl/webpayserver/initTransaction"));
        assertFalse(WebpayClient.safeFormUrl("https://webpay3gint.transbank.cl.example.com/webpayserver/initTransaction"));
        assertFalse(WebpayClient.safeFormUrl("https://webpay3g.transbank.cl/webpayserver/initTransaction"));
    }

    private WebpayClient.Result result(String order, UUID session, int amount, int response) {
        return new WebpayClient.Result("AUTHORIZED", BigDecimal.valueOf(amount), order, session.toString(), response);
    }
}
