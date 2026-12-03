package cl.pedidos360.pedidos;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

@Entity
public class Pedido {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true)
    private UUID eventoId;

    private String cuentaOwner;

    @NotNull
    private Long clienteId;

    @NotNull
    private Long productoId;

    @Positive
    private int cantidad;

    @NotNull
    private BigDecimal total;

    @Enumerated(EnumType.STRING)
    private EstadoPedido estado;

    private LocalDateTime fechaCreacion;

    protected Pedido() {
    }

    public Pedido(Long clienteId, Long productoId, int cantidad, BigDecimal total, EstadoPedido estado) {
        this(UUID.randomUUID(), clienteId, productoId, cantidad, total, estado);
    }

    public Pedido(UUID eventoId, Long clienteId, Long productoId, int cantidad, BigDecimal total, EstadoPedido estado) {
        this(eventoId, clienteId, productoId, cantidad, total, estado, null);
    }

    Pedido(UUID eventoId, Long clienteId, Long productoId, int cantidad, BigDecimal total, EstadoPedido estado, String cuentaOwner) {
        this.eventoId = eventoId;
        this.cuentaOwner = cuentaOwner;
        this.clienteId = clienteId;
        this.productoId = productoId;
        this.cantidad = cantidad;
        this.total = total;
        this.estado = estado;
        this.fechaCreacion = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public UUID getEventoId() {
        return eventoId;
    }

    public Long getClienteId() {
        return clienteId;
    }

    public void setClienteId(Long clienteId) {
        this.clienteId = clienteId;
    }

    public Long getProductoId() {
        return productoId;
    }

    public void setProductoId(Long productoId) {
        this.productoId = productoId;
    }

    public int getCantidad() {
        return cantidad;
    }

    public void setCantidad(int cantidad) {
        this.cantidad = cantidad;
    }

    public BigDecimal getTotal() {
        return total;
    }

    public void setTotal(BigDecimal total) {
        this.total = total;
    }

    public EstadoPedido getEstado() {
        return estado;
    }

    public void setEstado(EstadoPedido estado) {
        this.estado = estado;
    }

    public LocalDateTime getFechaCreacion() {
        return fechaCreacion;
    }

    @PrePersist
    void antesDeGuardar() {
        if (eventoId == null) {
            eventoId = UUID.randomUUID();
        }
        if (fechaCreacion == null) {
            fechaCreacion = LocalDateTime.now();
        }
        if (estado == null) {
            estado = EstadoPedido.RECIBIDO;
        }
    }
}
