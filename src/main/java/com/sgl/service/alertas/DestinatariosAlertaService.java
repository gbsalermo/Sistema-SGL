package com.sgl.service.alertas;

import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sgl.model.Laboratorio;
import com.sgl.model.Usuario;
import com.sgl.model.enums.PapelSistema;
import com.sgl.model.enums.SituacaoUsuario;
import com.sgl.repository.UsuarioRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class DestinatariosAlertaService {

    // ADMINISTRADOR_GERAL is excluded on purpose: a global admin does not manage a unit's labs.
    private static final Set<PapelSistema> PAPEIS_GESTAO =
            Set.of(PapelSistema.GESTOR, PapelSistema.ADMINISTRADOR_LOCAL);

    private final UsuarioRepository usuarioRepository;

    // Transactional because the responsável and unidade are lazy associations.
    @Transactional(readOnly = true)
    public DestinatariosAlerta resolver(Laboratorio laboratorio) {
        return resolver(laboratorio, gestoresDaUnidade(laboratorio.getUnidade().getId()));
    }

    /** Active GESTOR / ADMINISTRADOR_LOCAL users of the unit. */
    @Transactional(readOnly = true)
    public List<Usuario> gestoresDaUnidade(Long unidadeId) {
        return usuarioRepository.findGestoresDaUnidade(unidadeId, PAPEIS_GESTAO);
    }

    /**
     * Same as {@link #resolver(Laboratorio)} with the unit's gestores already loaded, so a run over
     * many labs queries them once per unit instead of once per lab.
     *
     * <p>Precondition: {@code laboratorio.getResponsavel()} must already be loaded (e.g. fetch-joined),
     * because this method is not transactional and would otherwise hit a lazy-loading error.
     */
    public DestinatariosAlerta resolver(Laboratorio laboratorio, List<Usuario> gestores) {
        Usuario responsavel = laboratorio.getResponsavel();
        if (estaAtivo(responsavel)) {
            return new DestinatariosAlerta(List.of(responsavel), gestores, false);
        }
        return new DestinatariosAlerta(gestores, gestores, true);
    }

    private boolean estaAtivo(Usuario usuario) {
        return usuario != null
                && Boolean.TRUE.equals(usuario.getAtivo())
                && usuario.getSituacao() == SituacaoUsuario.ATIVO;
    }
}
