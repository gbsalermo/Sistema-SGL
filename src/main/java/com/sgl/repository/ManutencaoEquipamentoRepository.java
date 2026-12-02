package com.sgl.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.sgl.model.ManutencaoEquipamento;
import com.sgl.model.enums.StatusManutencao;

public interface ManutencaoEquipamentoRepository extends JpaRepository<ManutencaoEquipamento, Long> {

    /** Busca por publicId restrita à unidade do equipamento (isolamento de tenant). */
    Optional<ManutencaoEquipamento> findByPublicIdAndEquipamentoLaboratorioUnidadePublicId(UUID id, UUID unidadeId);

    /** Histórico do equipamento, da manutenção mais recente para a mais antiga. */
    List<ManutencaoEquipamento> findByEquipamentoIdOrderByDataAberturaDescCriadoEmDesc(Long equipamentoId);

    /** Existe manutenção no status dado que mantém o equipamento parado? */
    boolean existsByEquipamentoIdAndStatusAndEquipamentoParadoTrue(Long equipamentoId, StatusManutencao status);

    boolean existsByEquipamentoIdAndStatus(Long equipamentoId, StatusManutencao status);

    boolean existsByEquipamentoId(Long equipamentoId);

    /** Manutenções do equipamento que não estão no status dado (usado para achar a última data do histórico). */
    List<ManutencaoEquipamento> findByEquipamentoIdAndStatusNot(Long equipamentoId, StatusManutencao status);

    /** Já existe manutenção do plano neste status? (ex.: já há uma AGENDADA para o plano) */
    boolean existsByPlanoIdAndStatus(Long planoId, StatusManutencao status);

    Optional<ManutencaoEquipamento> findFirstByPlanoIdAndStatus(Long planoId, StatusManutencao status);

    List<ManutencaoEquipamento> findByEquipamentoIdAndStatus(Long equipamentoId, StatusManutencao status);

    /**
     * Agenda/painel: manutenções pendentes (com data prevista) da unidade, opcionalmente de um
     * laboratório. A unidade vem do laboratório do equipamento (isolamento de tenant).
     */
    @Query("""
        SELECT m FROM ManutencaoEquipamento m
        JOIN FETCH m.equipamento e JOIN FETCH e.laboratorio l
        LEFT JOIN FETCH m.plano
        WHERE l.unidade.publicId = :unidadeId
          AND (:laboratorioId IS NULL OR l.publicId = :laboratorioId)
          AND m.status IN :status AND m.dataPrevista IS NOT NULL
        ORDER BY m.dataPrevista
        """)
    List<ManutencaoEquipamento> findAgendaPendente(UUID unidadeId, UUID laboratorioId, Collection<StatusManutencao> status);

    /**
     * Daily alert routine: pending maintenances (with a planned date) of every unit, skipping
     * inactive equipment. Runs without tenant context, so it must not filter by unidade. The
     * equipment's CURRENT lab (and its responsável) is fetched because it decides who is alerted.
     */
    @Query("""
        SELECT m FROM ManutencaoEquipamento m
        JOIN FETCH m.equipamento e JOIN FETCH e.laboratorio l JOIN FETCH l.unidade
        LEFT JOIN FETCH l.responsavel
        LEFT JOIN FETCH m.plano
        WHERE m.status IN :status AND m.dataPrevista IS NOT NULL
          AND e.situacao <> com.sgl.model.enums.SituacaoEquipamento.INATIVO
        ORDER BY m.dataPrevista, m.id
        """)
    List<ManutencaoEquipamento> findPendentesParaAlerta(Collection<StatusManutencao> status);

    // Relatório de manutenções: mesma regra de escopo do relatório de equipamentos. Os demais
    // filtros (período, tipo, status, prazo) são aplicados em Java: parâmetro LocalDate nulo
    // dentro de JPQL ("(:inicio IS NULL OR ...)") falha no Postgres.
    @Query("""
        SELECT m FROM ManutencaoEquipamento m
        JOIN FETCH m.equipamento e JOIN FETCH e.laboratorio l
        LEFT JOIN FETCH m.plano
        WHERE l.unidade.publicId = :unidadeId
          AND (:laboratorioId IS NULL OR l.publicId = :laboratorioId)
        """)
    List<ManutencaoEquipamento> findParaRelatorio(UUID unidadeId, UUID laboratorioId);
}
