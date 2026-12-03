package com.casaforno.casa_forno.repositories;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.casaforno.casa_forno.models.Pedido;
import com.casaforno.casa_forno.models.Usuario;

public interface PedidoRepository extends JpaRepository<Pedido, Long> {
    List<Pedido> findByUsuarioOrderByFechaDesc(Usuario usuario);

    Optional<Pedido> findByIdAndCorreoClienteIgnoreCase(Long id, String correoCliente);
}
