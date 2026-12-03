package com.sgl.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import jakarta.persistence.LockModeType;

import com.sgl.model.Equipamento;

public interface EquipamentoRepository extends JpaRepository<Equipamento, Long> {

    /** Busca por publicId garantindo que o equipamento pertence à unidade informada (isolamento de tenant). */
    Optional<Equipamento> findByPublicIdAndLaboratorioUnidadePublicId(UUID id, UUID unidadeId);

    /** Lista os equipamentos de um laboratório (da unidade informada), em ordem alfabética. */
    List<Equipamento> findByLaboratorioPublicIdAndLaboratorioUnidadePublicIdOrderByNomeAsc(UUID labId, UUID unidadeId);

    /**
     * Verifica patrimônio duplicado na unidade, ignorando maiúsculas/minúsculas.
     * Na criação, passe um UUID aleatório em "ignorar"; na edição, o publicId do próprio equipamento.
     */
    boolean existsByPatrimonioIgnoreCaseAndLaboratorioUnidadePublicIdAndPublicIdNot(
            String patrimonio, UUID unidadeId, UUID ignorar);

    // Relatório de equipamentos: todos os da unidade ou só os de um laboratório (laboratorioId nulo
    // = todos). O JOIN FETCH traz o laboratório junto, para o nome sair sem uma consulta por linha.
    @Query("""
        SELECT e FROM Equipamento e JOIN FETCH e.laboratorio l
        WHERE l.unidade.publicId = :unidadeId
          AND (:laboratorioId IS NULL OR l.publicId = :laboratorioId)
        ORDER BY l.nome, e.nome
        """)
    List<Equipamento> findParaRelatorio(UUID unidadeId, UUID laboratorioId);

    // Trava a linha do equipamento até o fim da transação (SELECT ... FOR UPDATE). Quem reserva o
    // mesmo equipamento ao mesmo tempo espera aqui; assim a conferência de sobreposição e a gravação
    // acontecem uma de cada vez e não sai reserva duplicada.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT e FROM Equipamento e WHERE e.id = :id")
    Optional<Equipamento> travarPorId(Long id);

    // Equipamentos que aparecem na tela de reserva: marcados como reserváveis, não baixados e de
    // laboratório ativo da unidade (laboratorioId nulo = todos).
    @Query("""
        SELECT e FROM Equipamento e JOIN FETCH e.laboratorio l
        WHERE e.reservavel = true
          AND e.situacao <> com.sgl.model.enums.SituacaoEquipamento.INATIVO
          AND l.ativo = true
          AND l.unidade.publicId = :unidadeId
          AND (:laboratorioId IS NULL OR l.publicId = :laboratorioId)
        ORDER BY l.nome, e.nome
        """)
    List<Equipamento> findReservaveis(UUID unidadeId, UUID laboratorioId);
}
