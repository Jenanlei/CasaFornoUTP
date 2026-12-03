package com.casaforno.casa_forno.models;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/**
 * Pedido pagado con Culqi. "usuario" es null cuando compró un visitante sin sesión;
 * en ese caso los datos de contacto quedan en nombreCliente / correoCliente / telefonoCliente.
 */
@Entity
@Table(name = "pedido")
@Getter
@Setter
public class Pedido {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "id_usuario")
    private Usuario usuario;

    @Column(nullable = false, length = 100)
    private String nombreCliente;

    @Column(nullable = false, length = 100)
    private String correoCliente;

    @Column(length = 9)
    private String telefonoCliente;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal total;

    /** TARJETA o YAPE. */
    @Column(nullable = false, length = 20)
    private String metodoPago;

    /** Estado que informa Culqi (approved). */
    @Column(nullable = false, length = 20)
    private String estadoPago;

    /** Id del cargo en Culqi (chr_test_...), para ubicar el pago en el CulqiPanel. */
    @Column(length = 60)
    private String culqiCargoId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EstadoPedido estado = EstadoPedido.PAGADO;

    @Column(nullable = false)
    private LocalDateTime fecha = LocalDateTime.now();

    @OneToMany(mappedBy = "pedido", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<DetallePedido> detalles = new ArrayList<>();
}
