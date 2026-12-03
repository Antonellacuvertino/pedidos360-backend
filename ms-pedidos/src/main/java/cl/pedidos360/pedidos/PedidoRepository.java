package cl.pedidos360.pedidos;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface PedidoRepository extends JpaRepository<Pedido, Long> {
    boolean existsByEventoId(UUID eventoId);
    List<Pedido> findByCuentaOwnerOrderByIdDesc(String owner, Pageable page);

    @Query("""
            select p from Pedido p where p.cuentaOwner = :owner
            or (p.cuentaOwner is null and p.eventoId in :webpayEvents) order by p.id desc
            """)
    List<Pedido> historialConWebpay(String owner, Collection<UUID> webpayEvents, Pageable page);
}
