<a id="readme-top"></a>

<div align="center">
  <img src="docs/LOGO.png" alt="SGL Logo" width="400" height="auto">

# SGL — Sistema de Gestão de Laboratórios

**Backend que centraliza o controle de estoque e automatiza processos para tornar a gestão de laboratórios mais organizada, eficiente e rastreável.**

`Java 17` · `Spring Boot 4.1` · `PostgreSQL` · `Flyway` · `Swagger/OpenAPI` · `PDF/XLSX`

</div>

## O que é o SGL?

**O SGL é uma plataforma de gestão de laboratórios que centraliza e automatiza processos, materiais e responsabilidades envolvidos na operação de um ou de vários laboratórios.**

Seu propósito vai além de consultar saldos ou acompanhar solicitações. O SGL conecta o **ciclo dos materiais** — desde o cadastro e a entrada no estoque até a liberação e as movimentações — às pessoas responsáveis por essas operações. Assim, a Gestão consegue saber o que está disponível, quem pode utilizar cada material e como seu uso é registrado.

Esse acompanhamento também alcança os resíduos e a identificação física dos materiais, oferecendo suporte à auditoria e à fiscalização, especialmente quando são necessários cuidados específicos de armazenamento e manuseio.

### A necessidade que deu origem ao projeto

O SGL nasceu de um problema concreto apresentado pela equipe responsável da **organização dos estoques e materiais dos laboratórios de uma Unidade da Embrapa**. A rotina dependia de **diversas planilhas e controles dispersos** para cadastros, saldos, entradas, saídas e acompanhamento de materiais. Além disso, a equipe precisava administrar pedidos e entregas, utilizando **um sistema genérico de terceiros** para parte das solicitações.

Em uma Unidade com vários laboratórios, esse trabalho não se limita a registrar produtos: envolve saber **quais materiais estão disponíveis, onde estão armazenados, quem pode solicitá-los, quem os liberou, como foram utilizados e o que precisa ser reposto, identificado ou fiscalizado**. Manter essas informações em ferramentas separadas exigia conciliação manual e dificultava uma visão integrada da operação.

Essa integração também precisa considerar **quem está autorizado a solicitar materiais e a qual laboratório eles se destinam**. Quando uma solicitação está associada a um projeto institucional, o SGL utiliza a hierarquia **Projeto → SCI → Atividade**: um Projeto reúne SCIs, cada SCI possui suas Atividades, e as participações e os vínculos das pessoas ajudam a determinar os laboratórios elegíveis. Essa estrutura serve para **contextualizar e rastrear o uso dos materiais**, não para gerenciar o conteúdo ou os resultados das pesquisas. As relações são apresentadas em mais detalhes no [modelo de domínio](#modelo-de-domínio--relações-fundamentais).

Na prática, a gestão passa a acompanhar o caminho de um material **desde o cadastro e a entrada física até sua autorização, movimentação, eventual devolução e registro para auditoria**. A integração com serviços corporativos da Embrapa permite aproveitar a identidade institucional dos usuários, enquanto o backend mantém as regras de autorização e a consistência das operações.

**Este repositório** contém a API do SGL: regras de negócio, autorização, transações de estoque, persistência e evolução do banco de dados. A interface utilizada por solicitantes e gestores está no [SGL-FRONTEND](https://github.com/gbsalermo/SGL-FRONTEND).

**Quem utiliza:** solicitantes (empregados e estagiários), orientadores e equipes de Gestão/Administração. O acesso e as ações disponíveis dependem do perfil, da Unidade e dos vínculos.

| Problema real | Resposta do SGL |
|---|---|
| Catálogos, saldos, entradas, saídas e alertas de estoque acompanhados em controles separados | Cadastro de produtos, estoque central por Unidade, indicadores de estoque baixo, vencimentos e histórico de movimentações |
| Lotes e recipientes com validade, diferentes apresentações e uso parcial | Controle físico por lote e recipiente, seleção FEFO/FIFO, fracionamento e rastreabilidade de baixas e devoluções |
| Pedidos de produtos em ferramenta externa e preparo de soluções tratado separadamente | Solicitação, análise, aprovação e entrega de materiais integradas ao estoque; solicitação e preparo de soluções em fluxo próprio |
| Pessoas e laboratórios vinculados a diferentes projetos, SCIs e atividades | Gestão de estagiários, orientadores, vínculos e participações para definir quem pode solicitar materiais em cada laboratório |
| Resíduos, identificação de materiais e fiscalização sem visão operacional integrada | Registros de resíduos e composição, rótulos, histórico e informações de apoio à identificação física e à fiscalização |
| Unidades e perfis com responsabilidades diferentes | Autenticação corporativa, controle de acesso por perfil e segregação de dados por Unidade |
| Conferência manual de informações e emissão de documentos | Painéis operacionais, relatórios PDF/XLSX, rótulos e documentos de entrada |

**Estado atual:** o SGL está **em produção** e segue em evolução contínua. **Versão do backend:** [**1.26.11-3**](https://git-cnpmf.nuvem.ti.embrapa.br/nti/sgl-api/tags/1.26.11-3). Informações detalhadas sobre arquitetura, decisões de implementação e melhorias em andamento estão disponíveis na [documentação técnica](docs/README.md).

## Objetivo

O objetivo do SGL é **centralizar e automatizar a gestão de materiais e estoques laboratoriais**, oferecendo à administração uma visão integrada dos recursos disponíveis, de sua utilização e das pessoas envolvidas nas operações.

Ao substituir controles dispersos por processos conectados, o sistema busca simplificar a rotina dos gestores, reduzir a dependência de registros manuais e garantir maior consistência nas informações. Cada operação passa a compor um histórico rastreável, permitindo acompanhar o uso dos materiais, identificar necessidades de reposição e apoiar decisões administrativas.

Mais do que organizar o estoque, o SGL procura estabelecer uma **gestão laboratorial estruturada, segura e auditável**, na qual a movimentação dos materiais esteja associada às autorizações, responsabilidades e procedimentos da instituição.

### Principais funcionalidades

- **Gestão de estoque:** catálogo de produtos, entradas e saídas, lotes e recipientes, fracionamento, vencimentos, estoque mínimo e seleção FEFO/FIFO.
- **Pedidos de materiais:** solicitação, análise, aprovação, entrega e devolução, com movimentações vinculadas ao estoque físico.
- **Soluções laboratoriais:** cadastro e modelos, solicitações, preparação e entrega em fluxo próprio.
- **Gestão de estagiários e vínculos:** acompanhamento de orientadores, participações e laboratórios autorizados, incluindo contextos de Projeto, SCI e Atividade.
- **Resíduos laboratoriais:** informação de resíduos, composição, avaliação, armazenamento e destinação.
- **Identificação e fiscalização:** rótulos de produtos, soluções e resíduos, documentos de entrada e rastreabilidade dos materiais.
- **Relatórios e indicadores:** consultas operacionais, histórico de movimentações, alertas e exportações PDF/XLSX.
- **Administração institucional:** organização de Unidades e laboratórios, perfis de acesso e integração com a identidade corporativa.

---

## Fluxos operacionais do SGL

O SGL integra diferentes processos da rotina laboratorial, desde a solicitação de materiais até o registro e acompanhamento de resíduos. Cada operação possui regras próprias de autorização, movimentação e rastreabilidade.

Os fluxogramas abaixo representam **dois exemplos de utilização do sistema**, não a totalidade dos processos, funcionalidades ou caminhos possíveis.

### Exemplo 1 — Solicitação de material

```mermaid
flowchart TD
    A["Solicitante autenticado"] --> B["Seleção do laboratório e contexto autorizado"]
    B --> C["Solicitação de material"]
    C --> D["Pedido pendente"]
    D --> E{"Análise da Gestão"}
    E -->|Rejeitado| F["Pedido encerrado sem baixa"]
    E -->|Aprovado| G["Baixa do estoque por FEFO/FIFO"]
    G --> H["Registro de lote e recipiente"]
    H --> I["Entrega do material"]
    I --> J["Histórico e rastreabilidade"]
```

*Exemplo do pedido de material. A criação não altera o estoque; a baixa ocorre na aprovação.*

### Exemplo 2 — Informação de resíduo laboratorial

```mermaid
flowchart TD
    A["Usuário autenticado"] --> B["Informação do resíduo"]
    B --> C["Composição e identificação"]
    C --> D["Registro com Código SGL"]
    D --> E["Análise da Gestão"]
    E --> F["Liberação para armazenamento"]
    F --> G["Armazenamento temporário"]
    G --> H["Despacho do resíduo"]
    H --> I["Histórico e rastreabilidade"]
```

*Exemplo do ciclo de um resíduo. Informar sua composição não gera automaticamente uma baixa no estoque de produtos.*

Os exemplos demonstram como o SGL relaciona as operações aos usuários responsáveis, preservando informações que auxiliam a Gestão no controle e na fiscalização dos materiais.

---

## Diferenciais e decisões que definem o SGL

O SGL foi construído para representar a realidade da gestão laboratorial, na qual controlar um material significa mais do que saber sua quantidade disponível. Algumas decisões de modelagem são fundamentais para essa proposta:

- **O estoque representa materiais físicos, não apenas números.** O controle considera lotes, recipientes, validade, apresentações e consumo parcial. As regras FEFO/FIFO e de fracionamento permitem registrar de onde o material saiu e evitar a abertura desnecessária de recipientes.

- **A solicitação respeita o contexto de quem utiliza o laboratório.** Cada solicitação leva em consideração as informações do solicitante, os materiais envolvidos e o contexto em que serão utilizados. Empregados e estagiários não seguem exatamente as mesmas regras: a participação de um estagiário em Projeto, SCI ou Atividade pode definir os laboratórios elegíveis para seus pedidos. Essa estrutura contextualiza o uso dos materiais, sem gerenciar a pesquisa em si.

- **Aprovar, movimentar e entregar não são a mesma coisa.** Em um pedido de material, a aprovação é o momento da baixa física, enquanto a entrega conclui o atendimento sem descontar novamente. Quando um cancelamento com restituição é permitido, o sistema utiliza o histórico das saídas para preservar a origem das quantidades devolvidas.

- **O estoque compartilhado possui controle de concorrência.** O SGL permite que diferentes laboratórios realizem solicitações simultâneas com segurança operacional. Durante a aprovação, transações e bloqueios no banco de dados coordenam as retiradas e revalidam o saldo físico, garantindo que as quantidades aprovadas respeitem a disponibilidade real de lotes e recipientes.

- **Produtos, soluções e resíduos têm naturezas diferentes.** Os produtos constituem a base do catálogo e dos pedidos de materiais, cuja aprovação pode gerar saídas do estoque físico. As soluções possuem um fluxo próprio de solicitação, preparação e entrega; os resíduos, por sua vez, são informados, analisados e acompanhados até o armazenamento e a destinação. Cada domínio preserva suas regras sem ser tratado como uma variação de um mesmo cadastro.

- **A gestão de estagiários vai além do cadastro de pessoas.** O sistema acompanha orientadores, períodos de vínculo, treinamento de segurança e participações em atividades, incluindo a possibilidade de associação a mais de um laboratório. Assim, a Gestão acompanha a situação do estagiário e as condições de sua atuação nos laboratórios.

- **A rastreabilidade acompanha a operação.** Movimentações, responsáveis, lotes, recipientes, identificação física e documentos permitem reconstruir o histórico dos materiais e apoiar a conferência e a fiscalização, em vez de depender apenas de registros manuais posteriores.

- **O sistema se adapta à estrutura institucional.** A integração com a identidade corporativa, a separação por Unidade e o tratamento de perfis e vínculos permitem operar em um ambiente com vários laboratórios. O backend concentra as regras de negócio e as validações das operações; a interface organiza a experiência de cada usuário. A **arquitetura multi-tenant por Unidade** utiliza o contexto da sessão autenticada para delimitar as operações e consultas institucionais.

- **As interfaces acompanham o papel de cada usuário.** Quem solicita um material encontra uma jornada voltada ao pedido e ao acompanhamento; quem o analisa e gerencia o estoque dispõe de ações e informações próprias da Gestão. Orientadores e administradores também acessam experiências adequadas às suas atribuições, sem transformar a mesma tela em um painel genérico para todos.

- **Os dashboards priorizam o que precisa de atenção.** Os painéis reúnem indicadores úteis à rotina, como pedidos pendentes, estoque baixo, vencimentos, movimentações e resíduos aguardando ações, oferecendo à Gestão uma visão rápida das necessidades operacionais.

- **Os relatórios refletem diferentes conjuntos de informações.** Em vez de uma consulta única e genérica, o SGL organiza relatórios específicos para estoque e lotes, movimentações, produtos, projetos, estagiários, resíduos e fiscalização, com filtros e exportações que apoiam conferências e decisões administrativas.

Essas decisões são o que conecta **estoque, pessoas e processos em uma gestão laboratorial integrada**. A descrição técnica dos mecanismos e as verificações de segurança ainda em andamento estão no [dossiê do projeto](docs/DOSSIE_PROJETO_SGL.md) e no [registro de revisão](docs/REGISTRO_PENDENCIAS_REVISAO_SGL_2026-11.md).

---

## Arquitetura

```text
HTTP / REST
     ↓
Controller
     ↓ RequestDTO / ResponseDTO
Service
     ↓
Repository
     ↓
PostgreSQL + Flyway
```

Responsabilidades:

```text
Controller  → contrato HTTP e validação de entrada
Service     → regra de negócio, transação e orquestração
Repository  → persistência e consultas
Model       → estado do domínio
DTO         → contrato público da API
```

### Como backend e frontend se conectam

```text
Solicitante / Orientador / Gestão / Administração
                    │ navegador
                    ▼
        Vue 3 + TypeScript (SGL-FRONTEND)
                    │ HTTPS, mesmo host
             Nginx: /api → sgl-api
                    │
                    ▼
      Spring Boot REST + JWT + TenantContext
          │                   │
  regras de negócio     gateway corporativo
          │             (integração institucional)
          ▼
    JPA + PostgreSQL 16
      │
    Flyway (V1–V48)
```

A infraestrutura de implantação versionada utiliza **containers separados para web e API**, Nginx servindo a SPA e encaminhando `/api` ao backend, além do PostgreSQL. A interface, a API e os vídeos da Ajuda têm ciclos de implantação distintos. O desenho de staging deve usar redes, volumes, banco e credenciais **isolados**, sem reutilizar a instalação institucional.

---

## Multitenancy por Unidade

O SGL foi estruturado para atender **diferentes Unidades da instituição** em um mesmo sistema. Cada Unidade reúne seus laboratórios, usuários e informações operacionais, mantendo um contexto próprio para a gestão.

Quando alguém acessa o SGL, o backend utiliza a **Unidade associada à sessão autenticada** como referência para as consultas e operações. Isso permite que vários laboratórios de uma mesma Unidade compartilhem processos e um estoque central, sem tratar todas as Unidades como um único ambiente de trabalho.

O **Administrador Geral** pode selecionar outra Unidade habilitada por meio de um mecanismo específico, sujeito às regras de autorização do sistema. Para os demais perfis, a Unidade de atuação é definida pela própria sessão.

A separação entre Unidades é uma das camadas de controle de acesso; as permissões sobre **quem pode consultar ou alterar cada registro** também precisam ser consideradas. A revisão aprofundada dessas regras e dos testes por titular e perfil está registrada no [acompanhamento técnico de pendências](docs/REGISTRO_PENDENCIAS_REVISAO_SGL_2026-11.md).

---

## Modelo de domínio — relações fundamentais

O domínio possui **relações hierárquicas e associações multilaboratório**; por isso, não é fiel reduzi-lo a uma árvore onde todo Projeto pertence necessariamente a um único Laboratório.

```text
Unidade
  ├─ Laboratórios                 ← mais de um por Projeto/pessoa, conforme vínculo
  ├─ Pessoas / perfis / vínculos  ← autorização e histórico
  └─ Estoque Central
       └─ Produto → Lote → Recipiente → Movimentação

Projeto ↔ Laboratório(s)
   └─ SCI
       └─ Atividade ← Participação do estagiário

Pedido de material / Pedido de solução
   ├─ solicitante + Laboratório de destino
   ├─ contexto Projeto/SCI/Atividade quando aplicável
   └─ itens e transições (aprovação, preparo/entrega/cancelamento)

Resíduo
   ├─ gerador + Laboratório + contexto quando aplicável
   ├─ composição de catálogo e/ou livre
   └─ análise, armazenamento e destinação
```

| Entidade/conceito | Significado |
|---|---|
| **Unidade e Laboratório** | Tenant institucional e locais operacionais, com laboratórios múltiplos autorizados |
| **Projeto / SCI / Atividade** | Contexto de pesquisa hierárquico; pode relacionar diferentes laboratórios |
| **Vínculo / Participação** | Período institucional e elegibilidade operacional da pessoa, especialmente do estagiário |
| **EstoqueCentral / Produto** | Saldo por Unidade e item de catálogo com unidade de controle |
| **Lote / Recipiente** | Validade, embalagem, estado físico de abertura e fração consumível |
| **Movimentação** | Histórico auditável de entradas, saídas, devoluções e descartes por origem física |
| **Pedido / Solução / Resíduo** | Processos com regras e ciclos de vida próprios; não são entidades intercambiáveis |

Este é um **mapa conceitual**: os relacionamentos e cardinalidades definitivos estão nas entidades, migrations e no [dossiê técnico](docs/DOSSIE_PROJETO_SGL.md).

---

## Estoque, FIFO e FEFO

O controle de estoque é um dos principais componentes do SGL. Diferentemente de um sistema que registra apenas quantidades disponíveis, ele considera a organização física dos materiais, permitindo acompanhar produtos por **lote, recipiente, validade e quantidade restante**.

A seleção dos materiais segue duas estratégias:

- **FEFO (First Expired, First Out):** prioriza os lotes com vencimento mais próximo, quando aplicável.
- **FIFO (First In, First Out):** prioriza a ordem de entrada para materiais não perecíveis.

O sistema também contempla o **fracionamento de embalagens**, permitindo consumir apenas parte de um recipiente sem perder a referência ao seu conteúdo original. As regras de retirada procuram aproveitar recipientes já abertos antes de abrir novos, evitando desperdícios e a abertura desnecessária de embalagens.

As apresentações e modalidades de retirada incluem itens **unitários, kits, caixas, garrafas e galões**, respeitando a unidade e as condições de consumo de cada produto.

Cada movimentação mantém a relação com sua origem física, permitindo identificar o material utilizado e preservar a consistência entre os lotes, recipientes e o estoque central.

---

## Gestão de produtos, soluções e resíduos

O SGL organiza três processos centrais da rotina laboratorial: **solicitar produtos disponíveis em estoque, solicitar o preparo de soluções e informar resíduos gerados nos laboratórios**. Eles compartilham o contexto institucional e a rastreabilidade, mas não seguem as mesmas regras nem representam a mesma operação.

### Como os processos se diferenciam

| Aspecto | Produtos | Soluções | Resíduos |
|---|---|---|---|
| **Finalidade** | Solicitar materiais do catálogo e do estoque | Solicitar a preparação e a entrega de uma solução | Informar e acompanhar materiais residuais gerados |
| **Cadastro e origem** | Catálogo de produtos e entrada física por lote e recipiente | Modelo reutilizável ou composição informada na solicitação | Modelo reutilizável ou registro manual da ocorrência |
| **Etapas principais** | Pedido pendente → aprovação → entrega | Pedido pendente → aprovação → preparação → entrega | Informação → análise → liberação → armazenamento → despacho |
| **Relação com o estoque** | A aprovação retira quantidades dos lotes e recipientes | A aprovação movimenta os componentes; o preparo segue um ciclo próprio | A composição informada não movimenta automaticamente o estoque |
| **Responsabilidades** | Solicitante e Gestão | Solicitante e Gestão responsável pelo preparo e entrega | Gerador, recebedor e Gestão nas etapas posteriores |
| **Rastreabilidade** | Pedido, movimentações, lotes e recipientes | Pedido, componentes e histórico do preparo | Composição, classificação, responsáveis e destinação |

### Cadastros e contexto institucional

O **catálogo de produtos** fundamenta as solicitações e o controle físico do estoque. Já as **soluções** e os **resíduos** admitem modelos reutilizáveis, sem impedir a definição de uma composição específica ou o registro manual de uma ocorrência.

Quando aplicável, pedidos e resíduos podem ser associados à estrutura **Projeto → SCI → Atividade** para contextualizar a origem ou a utilização dos materiais. Essa estrutura é cadastrada e mantida independentemente dos pedidos: Projeto, SCI e Atividade possuem **Código SEG** obrigatório, com validação de formato, hierarquia e coerência entre os níveis. O SEG identifica o contexto institucional; **não é o código de identificação de um resíduo**.

### Regras próprias de cada processo

**Pedidos de produtos.** A criação do pedido não reserva nem reduz o estoque. A Gestão analisa a solicitação e, na aprovação, ocorre a baixa física dos lotes e recipientes selecionados conforme as regras de estoque. A entrega não desconta novamente. Rejeições e cancelamentos seguem transições específicas; quando há restituição autorizada, ela preserva a origem das saídas anteriores.

**Pedidos de soluções.** Compartilham a estrutura de pedidos, mas possuem uma etapa de preparação: após a aprovação, passam para `EM_PREPARACAO`. Os componentes são movimentados na aprovação, enquanto a entrega conclui o atendimento. Se houver cancelamento durante o preparo, o sistema exige informar se a solução já foi fisicamente preparada, distinguindo situações em que os componentes podem ou não retornar ao estoque.

**Resíduos laboratoriais.** Representam uma ocorrência gerada no laboratório, e não um pedido de retirada. O solicitante informa composição, procedência e demais dados; a Gestão recebe, confere riscos e classificação, libera para armazenamento e registra a destinação. O histórico preserva tanto as informações declaradas quanto as decisões tomadas. A composição pode utilizar produtos do catálogo ou componentes livres, sem gerar automaticamente uma nova baixa de estoque.

### Concorrência e consistência do estoque

**Pedidos simultâneos não significam estoque reservado.** Se duas solicitações disputarem o mesmo saldo, a disponibilidade é reavaliada durante a aprovação. O backend utiliza **transações e bloqueios no banco de dados**, protegendo o estoque físico enquanto a retirada é processada; uma aprovação que excederia a quantidade utilizável é recusada, sem confirmar uma baixa incompatível com os lotes e recipientes.

### Identificação e histórico

Os resíduos recebem desde o registro um **Código SGL**, no formato `SGL-RES-AAAA-NNNNNN`. O código e a prévia de identificação não significam liberação imediata para impressão: o rótulo é autorizado somente após a etapa apropriada da análise pela Gestão.

Produtos e soluções também preservam seus registros operacionais e identificação física, vinculados aos respectivos processos. Para detalhes dos campos, estados, correções e critérios de liberação, consulte a [documentação do módulo de resíduos](docs/MODULO_RESIDUOS.md) e o [dossiê técnico](docs/DOSSIE_PROJETO_SGL.md).

---

## Relatórios e acompanhamento operacional

O SGL reúne informações dos diferentes módulos em uma **Central de Relatórios**, permitindo acompanhar a utilização de materiais, a movimentação do estoque e as atividades administrativas dos laboratórios.

Os relatórios utilizam os dados registrados durante as operações do sistema, preservando vínculos com laboratórios, responsáveis, produtos e, quando aplicável, Projetos, SCIs e Atividades. Dessa forma, a Gestão pode consultar informações consolidadas sem perder a possibilidade de investigar registros específicos.

### Relatórios disponíveis

| Área | Informações apresentadas |
|---|---|
| **Estoque e lotes** | Quantidades disponíveis, apresentações físicas, validade e situação dos recipientes |
| **Movimentações** | Entradas, saídas, devoluções, ajustes e descartes, com identificação de suas origens |
| **Produtos** | Informações do catálogo e dos materiais utilizados |
| **Projetos** | Contexto dos Projetos, incluindo SCIs, Atividades e participações |
| **Estagiários** | Informações institucionais e acompanhamento dos vínculos |
| **Resíduos** | Ocorrências registradas, classificação, situação e destinação |
| **Fiscalização** | Histórico rastreável das movimentações e dos recipientes envolvidos |
| **Pessoas por laboratório** | Distribuição e associação de pessoas aos laboratórios |

### Consultas, filtros e exportações

A Central permite consultar dados diretamente na interface e gerar documentos em **PDF e Excel (XLSX)**, utilizando filtros específicos para cada área.

O relatório de **Movimentações**, por exemplo, oferece duas formas de consulta:

- **Resumo:** apresenta indicadores sobre a quantidade de ocorrências por tipo de operação.
- **Detalhamento:** permite investigar movimentações específicas, considerando período, origem, produto, laboratório, contexto institucional e características físicas dos materiais.

Os relatórios de Estoque e Fiscalização também utilizam as informações de lotes e recipientes, permitindo acompanhar não apenas quantidades consolidadas, mas sua relação com os registros físicos de armazenamento e consumo.

### Rastreabilidade como base dos relatórios

Um dos diferenciais dessa estrutura é a integração com o histórico operacional do SGL.

Uma saída de estoque pode ser analisada considerando o produto movimentado, o lote utilizado, o recipiente afetado e a operação que originou a retirada.

Isso permite que os relatórios apoiem tanto o **acompanhamento cotidiano dos laboratórios** quanto atividades de conferência, auditoria e fiscalização, sem depender de controles paralelos para reconstruir as operações.

---

## Identidade e controle de acesso

O SGL utiliza a **identidade institucional da Embrapa** para autenticar pessoas e reconhecer sua Unidade de atuação. A API valida as credenciais nos serviços corporativos, consulta os dados institucionais e mantém o cadastro local sincronizado. A autenticação resulta em uma sessão própria do SGL, enquanto **permissões, vínculo com a Unidade e situação do usuário são verificados no backend**.

### Autenticação e sessão

O fluxo corporativo reúne `autenticacaoapi` e os serviços de pessoas (Empregado/Colaborador), com três endpoints principais: `POST /api/v1/auth/login`, `GET /api/v1/auth/me` e `GET /api/v1/auth/config`.

Depois do login, a API emite um **JWT HS256 com validade de cinco horas**, contendo somente o identificador público da pessoa. A cada requisição autenticada, o usuário é consultado novamente no banco: alterações de papéis, aprovação, bloqueio ou desativação passam a valer sem exigir um novo token. O token identifica a pessoa; não transporta CPF, Unidade nem papéis.

Empregados reconhecidos pela integração corporativa podem iniciar como usuários ativos, conforme as regras de provisionamento. Colaboradores e estagiários novos aguardam **aprovação de vinculação**, antes de acessar as operações do sistema. O cadastro e a liberação ficam vinculados à Unidade habilitada na instituição.

### Papéis, categoria e permissões

O modelo separa **papéis de sistema acumuláveis** (`GESTOR`, `ADMINISTRADOR_LOCAL` e `ADMINISTRADOR_GERAL`) da **categoria profissional** da pessoa (técnico, analista, pesquisador ou estagiário). A categoria descreve sua atuação institucional; os papéis concedem responsabilidades de gestão. Essa separação evita confundir cargo, atuação no laboratório e autoridade administrativa.

A API aplica as permissões por rota e por regra de negócio: a administração de cadastros é restrita aos administradores; os fluxos de gestão exigem os papéis correspondentes; e as solicitações permitidas a usuários operacionais são validadas com a identidade de quem realmente está autenticado. Concessão e retirada de papéis têm regras próprias, incluindo proteção contra autoadministração e remoção indevida dos últimos administradores.

A **Unidade em operação é derivada da sessão autenticada**. O cabeçalho `X-SGL-Unidade-Id` não permite a usuários comuns trocar de Unidade; apenas o administrador geral pode selecionar outra Unidade existente. As consultas e alterações com escopo institucional aplicam o contexto resolvido pelo backend.

### Equipes e responsabilidades por laboratório

Cada pessoa pode integrar **mais de uma equipe de laboratório**, por associação regular ou por vínculo operacional temporário. O responsável por um laboratório pode organizar sua equipe, incorporar pessoas, aprovar pendentes para aquele laboratório e administrar acessos temporários, sempre respeitando sua Unidade. Essa responsabilidade deriva da associação ao laboratório: **não equivale a receber o papel de Gestor ou Administrador**.

A gestão administrativa conserva controles mais amplos de usuários, papéis e cadastros. O histórico de vínculos, o escopo por laboratório e os registros de auditoria dão suporte à rastreabilidade das alterações de acesso.

### Ambientes e configuração

O login de demonstração não substitui a autenticação institucional: existe somente nos perfis `dev` e `demo` e suas rotas exigem acesso a partir da própria máquina. O backend de produção utiliza as credenciais corporativas e a configuração segura do JWT, sem depender dos usuários fictícios da DEMO.

Variáveis relevantes: `SGL_CORPORATE_BASE_URL`, `SGL_CORPORATE_AMBIENTE`, `SGL_CORPORATE_USERNAME`, `SGL_CORPORATE_PASSWORD`, `SGL_JWT_SECRET`, `SGL_CORS_ALLOWED_ORIGINS` e `SGL_PRIMEIRO_LOGIN_ADMIN`. Valores e segredos reais não são versionados. A opção de primeiro administrador é reservada à inicialização controlada de um ambiente novo.

Os detalhes de implementação ficam nos filtros de segurança, políticas de papéis e serviços de autenticação. A **homologação integrada da matriz de permissões, dos acessos entre Unidades e dos cenários negativos** continua sendo parte da avaliação de qualidade do sistema; a existência das regras no código não substitui os testes em ambiente representativo.
---

## Banco e migrations

Ambiente de desenvolvimento padrão:

```text
PostgreSQL
Hibernate ddl-auto=validate
Flyway habilitado
```

O Flyway versiona e aplica as alterações de esquema do banco. Cada evolução é registrada em uma nova migration, preservando o histórico das versões já aplicadas.

A `release` consultada contém **48 migrations SQL, V1 a V48**, em `src/main/resources/db/migration/`; V47/V48 cobrem vínculos multilaboratório e sinalização de laboratório fora dos vínculos do solicitante. A aplicação em produção usa validação de esquema e Flyway. A **presença de migration no Git não prova que foi aplicada numa instância**. O perfil `test` usa H2, `create-drop` e Flyway desabilitado; a homologação das migrations sobre PostgreSQL permanece aberta.

---

## Execução local

**A partir da raiz do repositório** (com Java 17 e variáveis de banco/credenciais apropriadas):

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

No Windows, usar `mvnw.cmd` ou terminal que execute `./mvnw`. O perfil `dev` é **somente local**; configurar PostgreSQL isolado e nunca usar dados institucionais para testes destrutivos.

**Demonstração isolada:** executar com `./mvnw spring-boot:run -Dspring-boot.run.profiles=demo` (ou `mvnw.cmd` no Windows) ativa H2 em memória e contas fictícias. Para entrar no frontend, utilizar **Entrar como desenvolvedor** com o login curto `ricardo.almeida`, **sem senha**. O formulário tradicional direciona à autenticação corporativa. Procedimento, demais contas e diagnóstico: [guia DEMO](docs/DEMO_APRESENTACAO_EMBRAPA.md).

```text
API local:  http://localhost:8080/api/v1
Swagger:    http://localhost:8080/swagger-ui/index.html
OpenAPI:    http://localhost:8080/v3/api-docs
```

Testes existentes (não executados nesta revisão):

```bash
./mvnw test
./mvnw verify
```

Esses comandos não substituem a verificação PostgreSQL/Flyway, segurança horizontal, carga, frontend E2E e impressão em hardware real, descritas no [plano de homologação](docs/PLANO_HOMOLOGACAO_NUVEM_MOBILE_2026-11-17.md).
---

## Evolução do projeto — referência de 17/11/2026

**A branch `release` já incorpora os fluxos que antigas anotações de outubro descreviam como pendentes.** A comparação técnica está nos dossiês; o quadro não substitui testes executados.

| Ciclo | Estado verificado por leitura do código |
|---|---|
| Etapas 1–6 | Bases operacionais, Projetos/SCI/Atividades, Estagiários/vínculos e fluxos históricos incorporados |
| Etapa 7 | Estoque físico, lote/recipiente, FEFO/FIFO, fracionamento e Soluções incorporados |
| Etapa 8 | Contextos elegíveis e Pedidos com regras distintas para empregados e estagiários incorporados |
| Etapa 9 | Relatórios consolidados, filtros e exportação PDF/XLSX presentes na `release` |
| Etapa 10 | Rótulos de Produto/Resíduo/Solução e documento de entrada presentes; impressão física Zebra **não homologada** nesta auditoria |
| Estagiários multilaboratório | V47/V48 e contratos de múltiplos laboratórios presentes; regressão E2E pendente |
| Etapas 12–13 de qualidade | Auditoria documental avançada, **execução de arquitetura/carga/E2E e homologação cloud/mobile pendentes** |

**Portões em aberto:** matriz de autorização por registro, migrações reais em PostgreSQL, testes completos, carga, integração corporativa e navegação Android/iOS por estagiários. [31 itens rastreados](docs/REGISTRO_PENDENCIAS_REVISAO_SGL_2026-11.md) não equivalem a 31 defeitos confirmados: incluem riscos, decisões, divergências e testes futuros.
---

### Como o projeto evoluiu

A evolução não foi apenas visual: cada ciclo incorporou uma restrição nova do domínio e obrigou as camadas a permanecerem coerentes.

```text
Protótipo e identidade de interface
  → cadastros e gestão de resíduos
  → hierarquia Projeto / SCI / Atividade e estágio
  → estoque físico por lotes e recipientes (FEFO/FIFO)
  → Pedidos e Soluções com contexto e baixa transacional
  → Relatórios, rótulos e impressão
  → identidade institucional com JWT e multilaboratório
  → auditoria e homologação integrada (fase atual de qualidade)
```

**Aprendizados documentados:** decisões de modelagem, migrations, conciliação entre frontend/backend, regressões identificadas e revisões de permissões estão preservadas nos [dossiês](docs/DOSSIE_PROJETO_SGL.md) e na [matriz técnica](docs/MATRIZ_COERENCIA_FRONTEND_BACKEND_2026-11-12.md). Não atribuímos métricas de adoção, economia ou performance que ainda não foram medidas ou publicadas.

---

## Documentação

| Documento | Papel |
|---|---|
| [`CONTINUIDADE.md`](CONTINUIDADE.md) | Estado e regra de retomada |
| [`docs/README.md`](docs/README.md) | Índice atual e documentos especializados |
| [`docs/DOSSIE_PROJETO_SGL.md`](docs/DOSSIE_PROJETO_SGL.md) | Mapa técnico consolidado |
| [`docs/GOVERNANCA_DOCUMENTAL.md`](docs/GOVERNANCA_DOCUMENTAL.md) | Precedência de documentos e histórico |
| [`docs/MATRIZ_COERENCIA_FRONTEND_BACKEND_2026-11-12.md`](docs/MATRIZ_COERENCIA_FRONTEND_BACKEND_2026-11-12.md) | Evidências estáticas frontend/backend |
| [`docs/REGISTRO_PENDENCIAS_REVISAO_SGL_2026-11.md`](docs/REGISTRO_PENDENCIAS_REVISAO_SGL_2026-11.md) | **Fila única** de riscos, decisões e correções posteriores |
| [`docs/ETAPA_12_PLANO_QUALIDADE_ARQUITETURA_CARGA_E2E.md`](docs/ETAPA_12_PLANO_QUALIDADE_ARQUITETURA_CARGA_E2E.md) | Testes transversais planejados |
| [`docs/PLANO_HOMOLOGACAO_NUVEM_MOBILE_2026-11-17.md`](docs/PLANO_HOMOLOGACAO_NUVEM_MOBILE_2026-11-17.md) | Ensaios CL-01–11 e MB-01–12, **não executados** |
| [`docs/AUDITORIA_REFERENCIAS_E_SINCRONIZACAO_2026-11-17.md`](docs/AUDITORIA_REFERENCIAS_E_SINCRONIZACAO_2026-11-17.md) | Links, workflows e checklist de MR |
| [`docs/SINCRONIZACAO_GITLAB_GITHUB.md`](docs/SINCRONIZACAO_GITLAB_GITHUB.md) | GitLab `release`, GitHub espelho, sincronizações e MRs |

Os documentos de etapa e exemplos antigos são **registros históricos**. Quando houver conflito, prevalecem o **código `release` verificado**, contratos OpenAPI e governança atuais. Nenhuma mudança funcional foi feita nesta revisão documental.
