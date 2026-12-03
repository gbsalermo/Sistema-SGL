# SGL — Registro central de auditoria: equipamentos, manutenções e reservas

Data de referência: 03/12/2026. Estado: auditoria estática inicial; nenhuma suíte executada nesta etapa, nenhum defeito reproduzido em ambiente real nesta revisão. Documento de trabalho, não autorização para correções. GitLab institucional é canônico; GitHub é espelho colaborativo.

## 1. Referências e escopo

| Referência | Backend (Sistema-SGL) | Frontend (SGL-FRONTEND) |
|---|---|---|
| Branch anterior dos READMEs, collab/docs-release-estado-2026-11 | 4507fe0 | 903832e |
| Release anterior ao domínio Equipamentos, 1.26.11-4 | 3f83509667a7be19683544d9d219d55fe4233fcf | 44c05380b0c1f0934d24776f7172684f48af795a |
| Primeira release auditada, 1.26.12-1 | 33781d338d90471a6a2989d68503ce8ba99cf726 | 53860cd0a658a09648a03df7196ed3036d9ae291 |
| Release atual auditada | 758040b50d959523cb0edddf5b5e4a79c21bdd18 (1.26.12-2) | 1939e43c956e6b1c49e1670eade395c03dcf8259 (1.26.12-6) |

Comparações: [backend equipamentos](https://github.com/gbsalermo/Sistema-SGL/compare/3f835096...33781d3), [frontend equipamentos](https://github.com/gbsalermo/SGL-FRONTEND/compare/44c0538...53860cd), [backend reservas](https://github.com/gbsalermo/Sistema-SGL/compare/33781d3...758040b), [frontend reservas](https://github.com/gbsalermo/SGL-FRONTEND/compare/53860cd...1939e43). Branches de README divergentes: usar como referência arquitetural/visual, não como diff exclusivo de funcionalidades. Primeira atualização: 51 commits backend e 34 frontend sobre release anterior; segunda: 5 e 17, respectivamente, sem divergência. Sincronização verificada no espelho GitHub, não por acesso direto ao GitLab. Migrations V53 equipamentos/manutenções, V54 planos, V55 versionamento, V56 alertas, V57 anexos, V58 reservas.

## 2. Contrato de aceitação — três comunicados do supervisor (síntese)

- Gestão lê/altera todos os laboratórios da unidade; responsável lê/altera os seus; membro consulta os seus. Menu Equipamentos e seletor laboratório. Nome obrigatório; marca, modelo, série, patrimônio, ano e observação opcionais.
- Manutenção histórica ou aberta: preventiva, corretiva, calibração, verificação; abertura, conclusão e serviço realizado; executor interno/externo, empresa, técnico, OS/NF, custo. Equipamento parado com manutenção aberta fica em manutenção.
- Agenda avulsa com tipo/data prevista, iniciar e concluir. Planos periódicos por meses, antecedência e primeira data, próxima automática após conclusão/cancelamento, suspensão/reativação.
- Prazo verde/amarelo/vermelho; painel inicial de próximas/atrasadas. Rotina diária às 7h: entrada na janela, D-7, D0, semanal no atraso; terceiro comunicado esclarece escalonamento ao atingir 15 dias e avisos de laboratório sem responsável à gestão. Clicar abre equipamento; e-mail era futuro nos primeiros comunicados, código atual contém opção de envio condicionada à configuração.
- Baixa com data/motivo, oculta por padrão, opção mostrar inativos, cancela agendadas.
- Relatórios em duas abas; gestão pela central ou Equipamentos, membros pelo botão Equipamentos; escopo autorizado. Equipamentos com dados cadastrais, situação, última/próxima manutenção e prazo. Manutenções por período, laboratório, equipamento, tipo, status e prazo, agrupadas por equipamento/laboratório; quantidades por tipo, custo, dias parados, percentual de preventivas/calibrações no prazo. Gerar prévia, exportar PDF/XLSX; alteração de filtros exige nova prévia.
- Anexos PDF/JPG/PNG até 10 MB, 20 por manutenção; gestão/responsável envia e remove com confirmação; membros consultam/baixam; inativos aceitam anexos.
- Reserva desativada por padrão; responsável/gestão habilita na edição. Qualquer pessoa ativa da unidade reserva equipamentos liberados inclusive de outros laboratórios, sem ampliar acesso à ficha. Seg–sex, 07:30–12:00 e 13:30–17:00, blocos de 30 minutos, mesmo dia, até 30 dias, arraste inclusive atravessando almoço. Agenda semanal desktop, diária mobile. Minhas reservas futuras e cancelamento antes do início. Ajuda contextual.
- Regras adicionais observadas no código (não confundir com requisitos explícitos): gestão/responsável pode cancelar reserva alheia do escopo; manutenção agendada/aberta sem parar apenas avisa, aberta com parada bloqueia a partir da abertura; baixa cancela reservas futuras.

## 3. Registro de achados

96 registros brutos (57 da primeira auditoria e 39 da segunda); não são 96 bugs. IDs preservados inclusive para duplicidades relacionadas. P1 alta, P2 média, P3 baixa, Decisão = prioridade a definir. Classificação inicial: A = comportamento/inconsistência observável estaticamente, R = risco a reproduzir, D = decisão de negócio ou regra adicional, M = melhoria/padronização, E = esclarecido por comunicado posterior. Todos pendentes de validação executável, salvo esclarecimento documental E. Para cada teste registrar ID, ambiente/commit, perfil, dados, passos, esperado, observado, evidência, resultado, responsável, data e decisão; estados: pendente, confirmado, descartado, melhoria aprovada, corrigido, validado. Não alterar produção para investigar.

### Equipamentos

| ID | Prioridade | Classe | Observação e investigação |
|---|---|---|---|
| EQ-01 | P1 | D | Exclusão definitiva de equipamento sem manutenção existe na API; comunicado só prevê baixa. Verificar histórico de reservas e decidir política de exclusão. |
| EQ-02 | P2 | D | Baixa bloqueada com manutenção aberta; regra adicional ao comunicado. Validar mensagem e decisão. |
| EQ-03 | P2 | D | Transferência de equipamento entre laboratórios proibida; decidir tratamento de patrimônio e histórico. |
| EQ-04 | P1 | R | Unicidade de patrimônio verificada antes de gravar; testar cadastros concorrentes e restrições do banco. |
| EQ-05 | P1 | R | Helper de visibilidade usa administrador ou vínculo, enquanto gestão também pode escrever. Rotas próprias de gestão não exigem vínculo: bloqueio não comprovado; testar regressão. |
| EQ-06 | P1 | R | Verificar acesso de estagiários vinculados por Projeto/SCI/Atividade e revogação de vínculo. |

### Manutenções e planos

| ID | Prioridade | Classe | Observação e investigação |
|---|---|---|---|
| MAN-01 | P2 | D | Conclusão direta de agendada sem iniciar: transição adicional, validar necessidade. |
| MAN-02 | P2 | D | Próxima ocorrência usa conclusão real; cancelamento usa data prevista anterior (ou abertura). Validar regra de calendário, fim de mês e atraso. |
| MAN-03 | P1 | R | API permite editar concluídas; verificar trilha das alterações e preservação dos valores anteriores. |
| MAN-04 | P1 | A | Editar data de conclusão após geração da próxima não recalcula a ocorrência seguinte; decidir comportamento. |
| MAN-05 | P1 | A | Guarda de equipamento inativo não é uniforme na atualização de manutenção e plano; validar acesso direto à API. |
| MAN-06 | P1 | R | Reativação verifica AGENDADA, não ABERTA; testar plano suspenso com ocorrência aberta. |
| MAN-07 | P1 | A | Reagendamento sobrescreve data prevista; investigar preservação do prazo original e indicador de pontualidade. |
| MAN-08 | P1 | R | Concorrência na criação, conclusão, suspensão, reativação e geração da próxima ocorrência; verificar constraints, versionamento e rollback. |

### Notificações

| ID | Prioridade | Classe | Observação e investigação |
|---|---|---|---|
| NOT-01 | P2 | E | Destinatários ordinários são responsáveis, não todos os membros; terceiro e-mail confirma. Gestão recebe avisos de laboratório sem responsável; testar. |
| NOT-02 | P2 | D | Marco de sete dias independente da antecedência configurada; testar antecedência menor, igual e maior que sete. |
| NOT-03 | P2 | E | Escalonamento >=15 dias: terceiro e-mail confirma exatamente 15; inconsistência contratual descartada, manter teste de fronteira. |
| NOT-04 | P1 | R | Notificações antigas após conclusão, cancelamento, reagendamento ou perda de acesso. |
| NOT-05 | P2 | R | Código já possui envio por e-mail condicionado à configuração; verificar habilitação efetiva, sem enviar mensagens reais em testes. |
| NOT-06 | P1 | R | Recuperação se servidor indisponível às 7h, deduplicação e repetição semanal. |

### Relatórios

| ID | Prioridade | Classe | Observação e investigação |
|---|---|---|---|
| REL-01 | P1 | A | Período prioriza abertura; manutenção aberta em novembro e concluída em dezembro pode ficar fora do relatório de dezembro. Definir semântica. |
| REL-02 | P1 | A | Soma dias parados por manutenção, dupla contagem em períodos simultâneos do mesmo equipamento. Ex.: dois intervalos de seis dias com três em comum somam 12, indisponibilidade efetiva 9. |
| REL-03 | P1 | A | Cancelada após paralisação contabiliza zero dias parados. |
| REL-04 | P1 | A | Dias parados não são recortados pelo período selecionado. |
| REL-05 | P1 | A | Indicador de pontualidade usa data prevista atual, alterável por reagendamento. |
| REL-06 | P2 | A | Filtro de equipamento prevalece sobre laboratório sem checagem explícita de compatibilidade. |
| REL-07 | P1 | R | Equivalência dos dados, filtros, agrupamentos, totais e indicadores em prévia, PDF e XLSX. |
| REL-08 | P2 | R | Histórico carregado e agrupado em memória; testar volume, latência e consumo. |

### Anexos

| ID | Prioridade | Classe | Observação e investigação |
|---|---|---|---|
| ANX-01 | P1 | R | Contagem antes de inserir pode permitir >20 anexos em uploads concorrentes. |
| ANX-02 | P1 | R | Arquivo gravado antes do registro; falha somente no commit pode deixar órfão. |
| ANX-03 | P2 | R | Assinatura inicial identifica formato, não garante integridade completa; testar conteúdo inválido/truncado. |
| ANX-04 | P1 | D | Remoção apaga registro e arquivo após commit; decidir trilha de remoção e retenção documental. |
| ANX-05 | P1 | R | Limite de 10 MB ponta a ponta: frontend, multipart, API, proxy e servidor. |
| ANX-06 | P1 | R | Persistência após reinício, atualização, backup e restauração; consistência banco e volume. |

### Visual e experiência — equipamentos

| ID | Prioridade | Classe | Observação e investigação |
|---|---|---|---|
| VIS-01 | P2 | M | Botões próprios em vez de componentes compartilhados. |
| VIS-02 | P2 | M | Modais com CSS exclusivo dialogo.css; alinhar padrões. |
| VIS-03 | P2 | M | Chips com cores fixas no tema claro; alinhar tokens e estados. |
| VIS-04 | P2 | M | Cabeçalhos e layout diferentes de Estoque, Projetos e Estagiários. |
| VIS-05 | P2 | M | Sem busca por nome, patrimônio, marca ou série. |
| VIS-06 | P2 | M | Sem filtros avançados por situação e prazo. |
| VIS-07 | P2 | M | Sem paginação na lista principal. |
| VIS-08 | P2 | R | Tabela sem contêiner próprio de rolagem horizontal; validar mobile. |
| VIS-09 | P2 | R | Formulários com duas colunas fixas; validar telas estreitas. |
| VIS-10 | P3 | M | Carregamento por texto simples; alinhar feedback. |
| VIS-11 | P2 | M | Edição, baixa e cancelamento têm tratamento visual semelhante; distinguir criticidade. |
| VIS-12 | P2 | M | Relatórios com controles e tabelas próprios; alinhar central existente. |
| VIS-13 | P2 | M | Ficha sem organização consolidada por seções e cartões. |
| VIS-14 | P2 | M | Uniformizar feedback de sucesso e erro. |
| VIS-15 | P2 | R | Revisar foco, teclado, Escape, acessibilidade dos modais. |
| VIS-16 | P2 | A | Sino mostra apenas 20 registros recentes, sem navegação para anteriores identificada. |
| VIS-17 | P2 | M | Hierarquia insuficiente entre ações primárias, secundárias e destrutivas; relacionar VIS-11. |

### Frontend — equipamentos

| ID | Prioridade | Classe | Observação e investigação |
|---|---|---|---|
| FRONT-01 | P1 | R | Troca rápida de laboratório: resposta antiga pode sobrescrever lista atual. |
| FRONT-02 | P1 | R | Mesmo risco no seletor de equipamentos dos relatórios. |
| FRONT-03 | P2 | A | Formulário aceita ano até 2100; backend rejeita futuro. |
| FRONT-04 | P2 | A | Campos não reproduzem todas as restrições do backend. |
| FRONT-05 | P2 | R | Exportação consulta novamente; dados podem mudar desde a prévia. |
| FRONT-06 | P2 | A | Falha ao carregar filtro de equipamentos dos relatórios é ignorada silenciosamente. |

### Reservas — regras e integridade

| ID | Prioridade | Classe | Observação e investigação |
|---|---|---|---|
| RES-01 | P1 | R | Disponibilidade lida antes do bloqueio pessimista, sem revalidação explícita após aquisição. |
| RES-02 | P1 | R | Reserva concorrente com baixa pode gerar ativa em equipamento inativo; testar duas ordens de commit. |
| RES-03 | P1 | R | Abertura de manutenção impeditiva concorrente com reserva; definir estado consistente. |
| RES-04 | P1 | D | Desmarcar reservável não trata explicitamente reservas futuras existentes; decidir preservar/cancelar e comunicar. |
| RES-05 | P2 | R | V58 não possui constraint de exclusão de intervalos; proteção depende do serviço e bloqueio. |
| RES-06 | P2 | R | Cancelamentos concorrentes podem sobrescrever autor/data; verificar histórico e idempotência. |
| RES-07 | Decisão | D | Mesmo usuário pode reservar equipamentos distintos no mesmo horário; definir se permitido. |
| RES-08 | P1 | A | ChronoUnit.MINUTES trunca segundos; horários como 08:00:15 podem passar validação de bloco. |
| RES-09 | P2 | R | Agora capturado antes de aguardar lock; horário pode expirar durante espera. |
| RES-10 | P1 | A | minhas() passa List.of() como bloqueios; flag de conflito com manutenção nunca verdadeira, apesar de interface exibir alerta. |
| RES-11 | P1 | D | Reservas existentes permanecem ativas após manutenção impeditiva; definir tratamento e aviso. |
| RES-12 | P2 | M | Não localizada notificação automática ao titular por manutenção ou cancelamento administrativo. |
| RES-13 | P1 | D | Baixa cancela reservas estritamente futuras, não as em andamento; definir tratamento, inclusive início igual a agora. |
| RES-14 | P1 | R | Exclusão definitiva precisa considerar histórico de reservas e FK de V58. |

### Segurança — reservas

| ID | Prioridade | Classe | Observação e investigação |
|---|---|---|---|
| SEG-01 | P1 | R | minhas() filtra usuário, não explicitamente unidade; testar administrador multiunidade e mudança de unidade. |
| SEG-02 | P2 | D | Agenda expõe nome e observação de terceiros da unidade; definir minimização e visibilidade. |
| SEG-03 | P1 | R | Rejeitar usuários inativos, pendentes e não autenticados na API; não confiar no menu. |
| SEG-04 | P1 | R | Agenda interlaboratorial não pode conceder acesso a ficha, manutenções, anexos ou relatórios de outro laboratório. |

### Visual e experiência — reservas

| ID | Prioridade | Classe | Observação e investigação |
|---|---|---|---|
| VIS-R01 | P2 | M | Cabeçalho diverge dos módulos consolidados. |
| VIS-R02 | P2 | M | Botões, seletores e campos próprios; reutilizar compartilhados. |
| VIS-R03 | P2 | M | Seletor sem busca. |
| VIS-R04 | P2 | M | Sem filtro independente de laboratório. |
| VIS-R05 | P2 | M | Confirmação em painel próprio; alinhar padrão sem perder contexto da grade. |
| VIS-R06 | P2 | M | Minhas reservas usa cartões próprios, sem busca, filtros ou paginação. |
| VIS-R07 | P1 | A | Seleção depende de eventos de ponteiro; sem alternativa explícita via teclado. |
| VIS-R08 | P1 | R | touch-action:none pode prejudicar rolagem mobile. |
| VIS-R09 | P1 | R | Captura implícita de ponteiro em toque pode impedir arraste entre blocos. |
| VIS-R10 | P2 | R | Altura mínima de 26px; testar alvos de toque. |
| VIS-R11 | P3 | M | Navegação ilimitada para semanas fora da janela de 30 dias. |
| VIS-R12 | P2 | A | Hoje não redefine explicitamente o dia selecionado no mobile. |
| VIS-R13 | P2 | R | Contraste, legibilidade e hierarquia claro/escuro; validar visualmente. |

### Frontend — reservas

| ID | Prioridade | Classe | Observação e investigação |
|---|---|---|---|
| FRONT-R01 | P1 | R | Resposta antiga pode sobrescrever agenda após troca rápida de equipamento. |
| FRONT-R02 | P1 | R | Mesmo risco ao trocar semanas. |
| FRONT-R03 | P1 | R | Agenda antiga permanece durante carga; seleção pode usar dados do equipamento anterior. |
| FRONT-R04 | P2 | A | Erro de primeira carga pode ficar invisível, pois mensagem depende de agenda existente. |
| FRONT-R05 | P2 | A | Navegador usa hora local, API usa America/Sao_Paulo; testar fusos. |
| FRONT-R06 | P2 | A | Frontend fixa seg–sex, backend configura dias; testar configuração divergente. |
| FRONT-R07 | P2 | M | Sem atualização periódica da disponibilidade identificada; avaliar necessidade, sem substituir validação do servidor. |
| FRONT-R08 | P2 | R | Após HTTP 409, recarrega agenda mas não necessariamente descarta seleção obsoleta. |

## 4. Evidências técnicas e pontos a preservar

Backend: src/main/java/com/sgl/service/{EquipamentoService,ManutencaoEquipamentoService,PlanoManutencaoService,RelatorioEquipamentosService,AnexoManutencaoService,AcessoLaboratorioPolicy,PrazoManutencao}.java; service/alertas/{MarcosAlertaManutencao,AlertaManutencaoRotina,DestinatariosAlertaService}.java; service/reservas/{ReservaEquipamentoService,HorarioReservas}.java; repository/{EquipamentoRepository,ReservaEquipamentoRepository}.java; config/ApiSecurityConfig.java; migration V53–V58. Frontend: src/modules/equipamentos/views/{EquipamentosView,EquipamentoDetalheView,RelatorioEquipamentosView}.vue; components/{dialogo.css,chipSituacao.css,EquipamentoFormDialog.vue}; utils/permissao.ts; src/modules/notificacoes/components/NotificacoesSino.vue; src/modules/reservas/views/{ReservarEquipamentoView,MinhasReservasView}.vue; utils/grade.ts; router/index.ts e layouts.

Preservar separação por domínio, autorização real na API, tenant, baixa com histórico, cálculo de situação por qualquer manutenção aberta impeditiva, proteção contra respostas antigas na ficha e prévia de relatórios, validação de anexos por conteúdo, rollback e testes existentes. Manter grade específica de agenda, com tokens e estados sem depender exclusivamente de cor. Referência visual: Estoque, Projetos, Estagiários, Relatórios e src/components/common (SglButton, SglIconButton, SglCard, SglSelect, SglTextField, SglStatusChip, SglBreadcrumb, SglFilterButton); validar APIs e compatibilidade antes de reutilizar. Não tratar esquemas da conversa como screenshots ou design aprovado.

### Concorrência de reservas

ReservaEquipamentoService.reservar é transacional, adquire PESSIMISTIC_WRITE em EquipamentoRepository.travarPorId e consulta existsSobreposicao antes de inserir. Intervalos semiabertos: r.inicio < fim AND r.fim > inicio, somente ATIVA. Consecutivas permitidas. Esperado HTTP 201 e 409 na disputa. ReservaConcorrenciaTest usa H2, duas threads, contextos independentes e verifica um sucesso, um conflito, um registro. Não foi executado nesta auditoria. V58 possui índices e FK/checks, não exclusion constraint. Não substituir estratégia antes de testar; verificar revalidação após lock, coordenação com manutenção/baixa/edição, cancelamento e isolamento PostgreSQL.

## 5. Próxima etapa — matriz inicial de testes automatizados

Revisar cobertura existente antes de adicionar testes; não duplicar nem alterar expectativas só para obter verde. Separar testes de caracterização do comportamento atual e testes de aceitação para regras confirmadas. Decisões pendentes não devem virar falhas obrigatórias sem aprovação.

| ID | Cenário | Invariante / esperado |
|---|---|---|
| CON-01 | Dois usuários mesmo equipamento/intervalo | 1 sucesso, 1 conflito, 1 ativa |
| CON-02 | Dez usuários mesmo intervalo | 1 sucesso, 9 conflitos |
| CON-03 | Sobreposição parcial | Apenas uma ativa |
| CON-04 | Intervalo contido | Apenas uma ativa |
| CON-05 | Intervalos adjacentes | Ambas permitidas |
| CON-06 | Equipamentos distintos | Ambas permitidas pela regra atual |
| CON-07 | Reserva vs baixa | Nenhuma nova ativa em inativo |
| CON-08 | Reserva vs desabilitação | Ordem consistente; política a aprovar |
| CON-09 | Reserva vs manutenção impeditiva | Bloqueio ou tratamento de conflito conforme ordem/política |
| CON-10 | Reserva vs cancelamento | Sem sobreposição final |
| CON-11 | Dois cancelamentos | Autor/data consistentes |
| CON-12 | Horário expira durante lock | Não gravar horário passado |
| CON-13 | Falha transacional | Rollback e liberação de lock |
| CON-14 | Repetir em PostgreSQL | Mesmas invariantes, transações reais |
| CON-15 | Carga em equipamentos distintos | Sem lock global desnecessário |

Cobrir também: migration de banco existente e vazio V53–V58, flag default false, compilação e suítes completas, segurança por perfil e tenant, UUID de outra unidade, usuário inativo/pendente, cadastro e patrimônio, baixa e histórico, transições e planos (fim de mês, conclusão/cancelamento, suspensão/reativação), notificações D-7/D0/D15 e deduplicação, relatórios e seus indicadores/exports, anexos (0/limite/limite+1, 19/20/21, upload concorrente, formatos inválidos, backup/restore), horários de borda 07:30/12:00/13:30/17:00, almoço, fim de semana, D+30/D+31, passado, segundos/nanos, intervalo invertido/nulo/multidia, fuso, respostas assíncronas fora de ordem e 409. Regressão estoque/pedidos/soluções/resíduos/estagiários/bolsas/projetos/permissões/menus/dashboard; testes de arquitetura, carga, fluxos integrados e mobile.

Novos testes de reservas existentes: backend ReservaEquipamentoControllerTest, ReservaEquipamentoRepositoryTest, HorarioReservasTest, ReservaConcorrenciaTest, ReservaEquipamentoServiceTest; frontend ReservasNoMenu.spec.ts, EquipamentoFormDialog.reservavel.spec.ts, EquipamentoDetalheView.reserva.spec.ts, reservaService.spec.ts, grade.spec.ts, MinhasReservasView.spec.ts, ReservarEquipamentoView.spec.ts. Há também testes alterados de segurança, equipamentos, relatórios, guards e ajuda. Equipamentos anteriores possuem testes de controllers, services, repositories, concorrência de manutenção, componentes, views, alertas e anexos. Inventariar métodos e executar antes de declarar cobertura.

## 6. Próxima etapa posterior — roteiro manual inicial

- Equipamentos: cadastro mínimo/completo, edição, patrimônio duplicado, baixa, inativos, permissões e troca de laboratório; validar vínculos e unidade.
- Manutenções: histórica, aberta com/sem parada, avulsa, iniciar/concluir/cancelar/reagendar, planos periódicos, suspensão/reativação, múltiplas abertas, datas, situação e painel.
- Notificações: responsável/gestão, laboratório sem responsável, marcos e clique; leitura e histórico; testar rotina controlada, não aguardar dias nem disparar e-mail real.
- Relatórios: abas, filtros, grupos, custo, dias parados e pontualidade com dados conhecidos; prévia e PDF/XLSX, mudar filtro e tentar exportar; membros e gestão.
- Anexos: PDF/JPG/PNG, limites, remover com confirmação, baixar como membro, inativos, persistência.
- Reserva: default desligado, liberar como responsável, negar membro, usuário de outro laboratório, blocos de 30 min, arraste e almoço, ocupados, 30 dias, navegação, minhas reservas, cancelamento próprio e administrativo.
- Integração: agendada avisa, manutenção sem parada permite, impeditiva bloqueia, reserva prévia afetada, conclusão libera, baixa cancela futuras; disputa por dois navegadores/sessões.
- Segurança: tentar acesso direto indevido à API, outra unidade, usuários pendentes/inativos, terceiros, documentos e histórico.
- Interface: desktop/mobile (agenda semanal/diária), temas claro/escuro, toque e rolagem, teclado/foco, contraste, tamanhos, estados vazio/carga/erro, troca rápida de equipamentos/semanas, ajuda contextual e vídeos.
- Executar em ambiente isolado, com dados fictícios e sem operações de escrita na produção. Registrar evidência por cenário.

## 7. Ordem de trabalho aprovada

1. Auditorias iniciais e registro central (este documento).
2. Integridade: fixar commits, dependências, builds, migrations, suítes atuais, persistência.
3. Revisar e ampliar testes automatizados, executar e documentar resultados.
4. Testes manuais e homologação, incluindo responsividade.
5. Consolidar achados, reproduções, duplicidades e decisões.
6. Padronização visual primeiro.
7. Correções de lógica depois.
8. Regressão completa, carga e validação integrada.
9. Documentação e integração institucional.

Nenhuma mudança funcional nesta branch de auditoria. Backend: código aplicado manualmente pelo usuário, com orientação por arquivo/função; frontend: branch colaborativa própria após aprovação. Não misturar produtos/bolsas ou README antigo; basear futuras mudanças em release validada e não efetuar merge/push em main ou release. Este documento centraliza ambas as auditorias em um único repositório para evitar divergência de registros; referenciar commits dos dois. Atualizar resultados no mesmo registro conforme execução; todos os testes permanecem pendentes.
