package com.sgl.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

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
}
