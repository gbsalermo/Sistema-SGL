package com.sgl.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.sgl.model.ReservaEquipamento;
import com.sgl.model.enums.StatusReserva;

public interface ReservaEquipamentoRepository extends JpaRepository<ReservaEquipamento, Long> {

    // Dois intervalos [a, b) e [c, d) se sobrepõem quando a < d e c < b. Encostadas (fim de uma =
    // início da outra) NÃO se sobrepõem. Só reservas ATIVAS contam.
    @Query("""
        SELECT COUNT(r) > 0 FROM ReservaEquipamento r
        WHERE r.equipamento.id = :equipamentoId
          AND r.status = com.sgl.model.enums.StatusReserva.ATIVA
          AND r.inicio < :fim AND r.fim > :inicio
        """)
    boolean existsSobreposicao(Long equipamentoId, LocalDateTime inicio, LocalDateTime fim);

    // Reservas ativas que tocam o período (para desenhar a agenda), já com quem reservou.
    @Query("""
        SELECT r FROM ReservaEquipamento r JOIN FETCH r.usuario
        WHERE r.equipamento.id = :equipamentoId
          AND r.status = com.sgl.model.enums.StatusReserva.ATIVA
          AND r.inicio < :ate AND r.fim > :de
        ORDER BY r.inicio
        """)
    List<ReservaEquipamento> findAtivasNoPeriodo(Long equipamentoId, LocalDateTime de, LocalDateTime ate);

    List<ReservaEquipamento> findByUsuarioPublicIdAndStatusAndFimAfterOrderByInicioAsc(
            UUID usuarioPublicId, StatusReserva status, LocalDateTime depoisDe);

    List<ReservaEquipamento> findByEquipamentoIdAndStatusAndInicioAfter(
            Long equipamentoId, StatusReserva status, LocalDateTime depoisDe);

    // Já limitada à unidade em operação: reserva de outra unidade "não existe" (404).
    Optional<ReservaEquipamento> findByPublicIdAndEquipamentoLaboratorioUnidadePublicId(UUID id, UUID unidadeId);
}
