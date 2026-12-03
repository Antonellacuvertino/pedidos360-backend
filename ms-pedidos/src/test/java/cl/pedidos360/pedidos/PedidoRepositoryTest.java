package cl.pedidos360.pedidos;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.PageRequest;

@DataJpaTest
class PedidoRepositoryTest {
    @Autowired
    private PedidoRepository repository;

    @Test
    void guardaPedido() {
        Pedido pedido = repository.save(new Pedido(1L, 2L, 3, BigDecimal.valueOf(15000), EstadoPedido.RECIBIDO));

        assertThat(pedido.getId()).isNotNull();
        assertThat(repository.findAll()).hasSize(1);
    }

    @Test
    void elHistorialSeparaCuentasInclusoSiUsanElMismoCliente() {
        var propio = guardar("cuenta-a");
        var ajeno = guardar("cuenta-b");
        var webpayAnterior = guardar(null);
        guardar(null);
        var page = PageRequest.of(0, 30);
        assertThat(repository.findByCuentaOwnerOrderByIdDesc("cuenta-a", page)).containsExactly(propio);
        assertThat(repository.historialConWebpay("cuenta-a", List.of(webpayAnterior.getEventoId(), ajeno.getEventoId()), page))
                .containsExactly(webpayAnterior, propio);
    }

    private Pedido guardar(String owner) {
        return repository.save(new Pedido(UUID.randomUUID(), 1L, 2L, 1, BigDecimal.TEN, EstadoPedido.RECIBIDO, owner));
    }
}
