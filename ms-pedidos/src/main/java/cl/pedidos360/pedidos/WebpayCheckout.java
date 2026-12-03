package cl.pedidos360.pedidos;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;

@Entity
class WebpayCheckout {
    @Id UUID id;
    @Column(nullable = false) String owner;
    @Column(nullable = false, unique = true, length = 64) String tokenHash;
    @Column(nullable = false) String buyOrder;
    @Column(nullable = false) int amount;
    @Column(nullable = false) String origin;
    @Column(nullable = false) Instant createdAt;
    @Column(nullable = false) String status;
    @Column(nullable = false, columnDefinition = "text") String basketJson;
    @Column(columnDefinition = "text") String receiptJson;

    protected WebpayCheckout() { }

    WebpayCheckout(UUID id, String owner, String tokenHash, String buyOrder, int amount,
            String origin, String basketJson) {
        this.id = id;
        this.owner = owner;
        this.tokenHash = tokenHash;
        this.buyOrder = buyOrder;
        this.amount = amount;
        this.origin = origin;
        this.basketJson = basketJson;
        createdAt = Instant.now();
        status = "PENDIENTE";
    }
}
