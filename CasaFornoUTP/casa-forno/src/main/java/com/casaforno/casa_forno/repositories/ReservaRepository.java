package com.casaforno.casa_forno.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import com.casaforno.casa_forno.models.Reserva;
import com.casaforno.casa_forno.models.Usuario;

public interface ReservaRepository extends JpaRepository<Reserva, Long>{

   List<Reserva> findByUsuarioOrderByFechaDescHoraDesc(Usuario usuario);
}