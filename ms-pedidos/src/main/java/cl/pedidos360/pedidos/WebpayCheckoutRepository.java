package cl.pedidos360.pedidos;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

interface WebpayCheckoutRepository extends JpaRepository<WebpayCheckout, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<WebpayCheckout> findByTokenHash(String tokenHash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<WebpayCheckout> findByIdAndStatus(UUID id, String status);

    Optional<WebpayCheckout> findByIdAndOwner(UUID id, String owner);
    List<WebpayCheckout> findTop30ByOwnerAndStatusOrderByCreatedAtDesc(String owner, String status);
}
