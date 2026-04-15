<<<<<<< HEAD
<p align="center">
  <h1 align="center">♻️ SUCATA.net</h1>
  <p align="center">
    <strong>Sistema de Controle de Estoque para Materiais Recicláveis</strong>
  </p>
  <p align="center">
    MVP — Mobile-first · Java 17 / Spring Boot 3 · Angular 16 · MySQL 8
  </p>
</p>

---

## 📋 Índice

- [Sobre o Projeto](#-sobre-o-projeto)
- [Funcionalidades do MVP](#-funcionalidades-do-mvp)
- [Arquitetura](#-arquitetura)
- [Stack Tecnológico](#-stack-tecnológico)
- [Módulos do Sistema](#-módulos-do-sistema)
- [Modelo de Dados](#-modelo-de-dados)
- [Regras de Negócio](#-regras-de-negócio)
- [Fluxo Principal do Usuário](#-fluxo-principal-do-usuário)
- [API — Endpoints](#-api--endpoints)
- [Como Rodar Localmente](#-como-rodar-localmente)
- [Estrutura do Projeto](#-estrutura-do-projeto)
- [Backlog v2 — Próximas Evoluções](#-backlog-v2--próximas-evoluções)
- [Licença](#-licença)

---

## 🎯 Sobre o Projeto

O **SUCATA.net** é um sistema de gestão de estoque voltado para empresas de materiais recicláveis (sucata). O MVP foi projetado para resolver o problema mais crítico do dia-a-dia operacional: **saber exatamente quanto de cada material tem no pátio, em tempo real**.

### Problema que resolve

- Controle manual (caderno/planilha) gera erros e atrasos
- Falta de visibilidade sobre estoque mínimo e alertas
- Sem rastreabilidade das movimentações (quem fez, quando, quanto)
- Dificuldade de acesso rápido no pátio (celular)

### Para quem é

- **Administradores**: cadastram materiais, definem estoque mínimo, veem dashboards
- **Operadores de pátio**: registram entradas e saídas de material via celular

---

## ✅ Funcionalidades do MVP

| Módulo | Funcionalidade | Perfis |
|--------|----------------|--------|
| 🔐 **Auth** | Login com JWT (access + refresh token) | Todos |
| 📊 **Dashboard** | Visão geral: totais, alertas de estoque baixo, últimas movimentações | Todos |
| 📦 **Estoque** | Consulta rápida com busca por nome e indicadores visuais de alerta | Todos |
| ↕️ **Movimentações** | Registro de entrada/saída/ajuste com rastreabilidade completa | Todos |
| 🏷️ **Materiais** | CRUD completo (cadastro, edição, desativação) | Admin |
| 📱 **Mobile-first** | Interface otimizada para uso no pátio via celular | Todos |

---

## 🏗️ Arquitetura

### Visão Geral dos Containers

```
┌─────────────────────────────────────────────────────────────┐
│                    Docker Network                            │
│                                                              │
│  ┌──────────────┐     ┌──────────────────┐   ┌───────────┐ │
│  │   Frontend    │────▶│     Backend      │──▶│   MySQL   │ │
│  │  Nginx :80    │ /api│  Spring Boot     │   │   :3306   │ │
│  │  Angular SPA  │     │  :8080           │   │           │ │
│  └──────────────┘     └──────────────────┘   └───────────┘ │
│       ▲                       ▲                    │        │
│       │                       │                    ▼        │
│  localhost:4200         localhost:8080         Volume        │
│                         /swagger-ui           mysql_data    │
└─────────────────────────────────────────────────────────────┘
```

### Arquitetura do Backend (Layered / Hexagonal simplificada)

```
┌──────────────────────────────────────────────────────────┐
│                    interfaces/rest                        │
│  Controllers · GlobalExceptionHandler                    │
│  (Recebe HTTP, delega para Application, retorna DTOs)    │
├──────────────────────────────────────────────────────────┤
│                    application                           │
│  Services (AuthService, MaterialService, etc.)           │
│  DTOs (Request/Response)                                 │
│  (Orquestra regras de negócio, transações)               │
├──────────────────────────────────────────────────────────┤
│                    domain                                │
│  Entities (Material, MovimentacaoEstoque, Usuario)       │
│  Enums (TipoMovimentacao, UnidadeMedida, Role)           │
│  Repositories (interfaces)                               │
│  Exceptions (BusinessException, etc.)                    │
├──────────────────────────────────────────────────────────┤
│                    infrastructure                        │
│  SecurityConfig · JwtTokenProvider · JwtFilter           │
│  DataSeeder · OpenApiConfig                              │
│  (Implementações técnicas, configs)                      │
└──────────────────────────────────────────────────────────┘
```

### Arquitetura do Frontend (Angular Modular)

```
src/app/
├── core/               ← Serviços globais, models, guards, interceptors
│   ├── models.ts       ← Interfaces TypeScript (tipagem forte)
│   ├── services.ts     ← AuthService, MaterialService, etc.
│   ├── auth.guard.ts   ← Proteção de rotas
│   └── jwt.interceptor.ts ← Injeção automática de JWT
│
├── features/           ← Lazy-loaded feature modules
│   ├── auth/           ← Login
│   ├── dashboard/      ← Dashboard resumido
│   ├── stock/          ← Consulta rápida de estoque
│   ├── movements/      ← Histórico + registro de movimentações
│   └── materials/      ← CRUD de materiais (Admin)
│
├── app-routing.module.ts ← Lazy loading por feature
└── app.component.*     ← Shell com navegação
```

---

## 🛠️ Stack Tecnológico

| Camada | Tecnologia | Versão |
|--------|-----------|--------|
| **Backend** | Java | 17 |
| | Spring Boot | 3.1.5 |
| | Spring Security | 6.x (JWT stateless) |
| | Spring Data JPA | 3.x (Hibernate 6) |
| | Flyway | Migrations versionadas |
| | Lombok | Boilerplate reduction |
| | SpringDoc OpenAPI | Swagger UI auto-gerado |
| | Spring Actuator | Health checks |
| **Frontend** | Angular | 16.2 |
| | TypeScript | 5.1 |
| | RxJS | 7.8 |
| **Banco de Dados** | MySQL | 8.0 |
| **Infra** | Docker + Docker Compose | Multi-stage builds |
| | Nginx | 1.25 (reverse proxy + SPA) |
| **CI** | GitHub Actions | Build + Test + Integration |

---

## 📦 Módulos do Sistema

### 🔐 Autenticação (`auth`)

- Login com **credenciais** (login + senha)
- Tokens **JWT** com access token (24h) e refresh token (30 dias)
- Refresh transparente via interceptor Angular
- Dois perfis: **ADMIN** e **OPERADOR**
- Usuários pré-criados no startup (DataSeeder):
  - `admin` / `admin123` (ADMIN)
  - `operador` / `oper123` (OPERADOR)

### 📊 Dashboard

- Total de materiais cadastrados
- Total de materiais em **alerta de estoque baixo**
- Lista dos materiais em alerta (abaixo do estoque mínimo)
- Últimas 10 movimentações realizadas

### 📦 Estoque

- Consulta rápida de todos os materiais ativos
- Busca por nome
- Indicador visual de alerta (vermelho/amarelo) quando estoque ≤ mínimo
- Exibe quantidade atual e unidade (KG ou UN)

### ↕️ Movimentações

- **Registro**: Entrada, Saída, Ajuste Positivo, Ajuste Negativo
- Cada movimentação é **imutável** (append-only)
- Salva: quantidade anterior → quantidade posterior
- Rastreia **quem** fez a operação e **quando**
- Histórico **paginado** com filtros por material, tipo e período
- Lock pessimista no material para **evitar concorrência**

### 🏷️ Materiais (Admin)

- Cadastro com nome, unidade de medida (KG/UN) e estoque mínimo
- Validação de **nome duplicado** (case insensitive)
- **Edição** de nome, unidade e estoque mínimo
- **Desativação inteligente**: soft-delete se tem movimentações, hard-delete se não tem

---

## 🗃️ Modelo de Dados

```
┌───────────────────┐       ┌──────────────────────────┐       ┌───────────────┐
│     usuario       │       │  movimentacao_estoque     │       │   material    │
├───────────────────┤       ├──────────────────────────┤       ├───────────────┤
│ id (PK)           │──┐    │ id (PK)                  │    ┌──│ id (PK)       │
│ nome              │  │    │ material_id (FK) ────────┼────┘  │ nome (UNIQUE) │
│ login (UNIQUE)    │  └────│ usuario_id (FK)          │       │ unidade_medida│
│ senha (BCrypt)    │       │ tipo (ENUM)              │       │ qtd_atual     │
│ role (ENUM)       │       │ quantidade               │       │ estoque_min   │
│ ativo             │       │ quantidade_anterior      │       │ ativo         │
│ created_at        │       │ quantidade_posterior      │       │ created_at    │
│ updated_at        │       │ observacao               │       │ updated_at    │
└───────────────────┘       │ created_at               │       └───────────────┘
                            └──────────────────────────┘
```

### Enums

| Enum | Valores | Descrição |
|------|---------|-----------|
| `Role` | `ADMIN`, `OPERADOR` | Perfil de acesso do usuário |
| `TipoMovimentacao` | `ENTRADA`, `SAIDA`, `AJUSTE_POSITIVO`, `AJUSTE_NEGATIVO` | Tipo de movimentação de estoque |
| `UnidadeMedida` | `KG`, `UN` | Unidade de medida do material |

---

## 📏 Regras de Negócio

### Estoque

| # | Regra | Detalhe |
|---|-------|---------|
| RN-01 | **Estoque nunca negativo** | `SAIDA` e `AJUSTE_NEGATIVO` validam saldo antes de executar |
| RN-02 | **Movimentação imutável** | Registros são append-only, nunca editados ou excluídos |
| RN-03 | **Rastreabilidade total** | Toda movimentação registra: quem, quando, quanto, de/para |
| RN-04 | **Lock pessimista** | Uso de `SELECT FOR UPDATE` para evitar race conditions |
| RN-05 | **Alerta automático** | Material entra em alerta quando `qtd_atual ≤ estoque_mínimo` (com mínimo > 0) |

### Materiais

| # | Regra | Detalhe |
|---|-------|---------|
| RN-06 | **Nome único** | Case insensitive. Não permite materiais com mesmo nome |
| RN-07 | **Soft-delete** | Material com movimentações é desativado (não excluído) |
| RN-08 | **Hard-delete** | Material sem movimentações é excluído permanentemente |
| RN-09 | **Material inativo** | Não pode registrar movimentação em material desativado |

### Autenticação

| # | Regra | Detalhe |
|---|-------|---------|
| RN-10 | **JWT Stateless** | Sem sessão no servidor. Token contém claims de identidade |
| RN-11 | **Refresh Token** | Renovação transparente de access token sem re-login |
| RN-12 | **RBAC** | ADMIN: CRUD materiais. OPERADOR: leitura + movimentações |
| RN-13 | **Senha BCrypt** | Hashing seguro com BCryptPasswordEncoder |

---

## 👤 Fluxo Principal do Usuário

### Fluxo do Operador (uso diário)

```
1. Login
   └─▶ Tela de login → credenciais → JWT armazenado

2. Dashboard (tela inicial)
   └─▶ Visão rápida: alertas, últimas movimentações

3. Consulta de Estoque
   └─▶ Busca por nome → vê quantidade e unidade → identifica alertas

4. Registro de Movimentação
   ├─▶ Seleciona material
   ├─▶ Escolhe tipo: ENTRADA ou SAIDA
   ├─▶ Informa quantidade
   ├─▶ Adiciona observação (opcional)
   └─▶ Confirma → estoque atualizado em tempo real

5. Histórico
   └─▶ Filtros (material, tipo, período) → timeline paginada
```

### Fluxo do Administrador

```
1–5. (Mesmo fluxo do Operador, com acesso adicional a:)

6. Gestão de Materiais
   ├─▶ Cadastra novo material (nome, unidade, estoque mínimo)
   ├─▶ Edita material existente
   └─▶ Desativa material que não é mais utilizado
```

---

## 🔌 API — Endpoints

Base URL: `http://localhost:8080`

### Autenticação

| Método | Endpoint | Descrição | Auth |
|--------|----------|-----------|------|
| `POST` | `/api/auth/login` | Autenticar e obter tokens | ❌ Público |
| `POST` | `/api/auth/refresh` | Renovar access token | ❌ Público |
| `GET` | `/api/auth/me` | Dados do usuário logado | ✅ JWT |

### Dashboard

| Método | Endpoint | Descrição | Auth |
|--------|----------|-----------|------|
| `GET` | `/api/dashboard` | Dashboard resumido (totais, alertas, últimas mov.) | ✅ JWT |

### Materiais

| Método | Endpoint | Descrição | Auth |
|--------|----------|-----------|------|
| `GET` | `/api/materiais` | Listar materiais ativos (busca opcional: `?busca=cobre`) | ✅ JWT |
| `GET` | `/api/materiais/{id}` | Buscar material por ID | ✅ JWT |
| `POST` | `/api/materiais` | Cadastrar novo material | ✅ ADMIN |
| `PUT` | `/api/materiais/{id}` | Atualizar material | ✅ ADMIN |
| `DELETE` | `/api/materiais/{id}` | Desativar/excluir material | ✅ ADMIN |

### Movimentações

| Método | Endpoint | Descrição | Auth |
|--------|----------|-----------|------|
| `POST` | `/api/movimentacoes` | Registrar movimentação de estoque | ✅ JWT |
| `GET` | `/api/movimentacoes` | Listar movimentações (filtros e paginação) | ✅ JWT |
| `GET` | `/api/movimentacoes/{id}` | Detalhe de uma movimentação | ✅ JWT |

**Filtros de Movimentações** (query params):

| Parâmetro | Tipo | Exemplo |
|-----------|------|---------|
| `materialId` | Long | `?materialId=1` |
| `tipo` | Enum | `?tipo=ENTRADA` |
| `dataInicio` | ISO DateTime | `?dataInicio=2026-03-01T00:00:00` |
| `dataFim` | ISO DateTime | `?dataFim=2026-03-31T23:59:59` |
| `page` | int | `?page=0` (default: 0) |
| `size` | int | `?size=20` (default: 20) |

### Monitoramento

| Método | Endpoint | Descrição | Auth |
|--------|----------|-----------|------|
| `GET` | `/actuator/health` | Health check (Docker/K8s) | ❌ Público |

### Documentação

| URL | Descrição |
|-----|-----------|
| `/swagger-ui.html` | Swagger UI interativo |
| `/v3/api-docs` | OpenAPI 3.0 JSON spec |

### Códigos de Erro Padronizados

| HTTP Code | Erro | Quando |
|-----------|------|--------|
| `400` | Dados inválidos | Validação de campos (Bean Validation) |
| `401` | Autenticação falhou | Credenciais erradas ou token expirado |
| `403` | Acesso negado | OPERADOR tentando ação de ADMIN |
| `404` | Recurso não encontrado | Material ou movimentação inexistente |
| `409` | Material duplicado | Nome de material já existe |
| `422` | Estoque insuficiente | Saída maior que saldo disponível |
| `500` | Erro interno | Erro inesperado no servidor |

---

## 🚀 Como Rodar Localmente

### Pré-requisitos

- [Docker Desktop](https://www.docker.com/products/docker-desktop) instalado e rodando
- Portas livres: `3306` (MySQL), `8080` (Backend), `4200` (Frontend)

### 1. Clonar o repositório

```bash
git clone https://github.com/seu-usuario/sucata-net.git
cd sucata-net
```

### 2. Configurar variáveis de ambiente

```bash
# Copiar template (ou usar o .env padrão que já vem pronto)
cp .env.example .env
```

### 3. Subir tudo com um comando

```bash
docker compose up -d --build
```

### 4. Acompanhar o startup

```bash
docker compose logs -f
```

Aguarde até ver:
- `sucatanet-mysql` → `ready for connections`
- `sucatanet-backend` → `Started SucataNetApplication`
- `sucatanet-frontend` → nginx rodando

### 5. Acessar o sistema

| Serviço | URL |
|---------|-----|
| 🖥️ **Frontend** | http://localhost:4200 |
| 📚 **Swagger UI** | http://localhost:8080/swagger-ui.html |
| 🔍 **Health Check** | http://localhost:8080/actuator/health |

### 6. Credenciais de acesso

| Usuário | Senha | Perfil |
|---------|-------|--------|
| `admin` | `admin123` | Administrador (acesso total) |
| `operador` | `oper123` | Operador (consulta + movimentações) |

### Comandos úteis (Makefile)

```bash
make up          # Subir serviços
make down        # Parar serviços
make rebuild     # Rebuild + restart
make logs        # Logs de todos os serviços
make backend-logs # Logs só do backend
make status      # Status dos containers
make health      # Verificar saúde de cada serviço
make db-shell    # Abrir MySQL CLI
make reset       # Reset total (apaga dados + reconstrói)
```

### Modo desenvolvimento (sem Docker)

Para desenvolvimento do frontend com hot-reload:

```bash
# Terminal 1: Backend + MySQL via Docker
docker compose up -d mysql backend

# Terminal 2: Frontend com ng serve (hot reload)
cd frontend
npm install
npm start
# → http://localhost:4200 (proxy para backend:8080)
```

---

## 📁 Estrutura do Projeto

```
sucata-net/
├── .env                              ← Variáveis de ambiente (não commitado)
├── .env.example                      ← Template de variáveis
├── .gitignore                        ← Gitignore raiz
├── docker-compose.yml                ← Orquestração Docker (3 services)
├── Makefile                          ← Atalhos de desenvolvimento
├── README.md                         ← Este arquivo
│
├── .github/workflows/
│   └── ci.yml                        ← GitHub Actions CI pipeline
│
├── infra/
│   └── mysql/init/
│       └── 01-init.sql               ← Script de inicialização do MySQL
│
├── backend/                          ← Spring Boot 3 + Java 17
│   ├── Dockerfile                    ← Multi-stage: Maven → JRE Alpine
│   ├── .dockerignore
│   ├── pom.xml
│   └── src/main/
│       ├── java/com/sucatanet/api/
│       │   ├── SucataNetApplication.java
│       │   ├── domain/
│       │   │   ├── model/            ← Entities & Enums
│       │   │   │   ├── Material.java
│       │   │   │   ├── MovimentacaoEstoque.java
│       │   │   │   ├── Usuario.java
│       │   │   │   ├── TipoMovimentacao.java
│       │   │   │   ├── UnidadeMedida.java
│       │   │   │   └── Role.java
│       │   │   ├── repository/       ← Spring Data JPA interfaces
│       │   │   │   ├── MaterialRepository.java
│       │   │   │   ├── MovimentacaoEstoqueRepository.java
│       │   │   │   └── UsuarioRepository.java
│       │   │   └── exception/        ← Domain exceptions
│       │   │       ├── BusinessException.java
│       │   │       ├── EstoqueInsuficienteException.java
│       │   │       ├── MaterialDuplicadoException.java
│       │   │       └── ResourceNotFoundException.java
│       │   ├── application/
│       │   │   ├── service/          ← Business logic
│       │   │   │   ├── AuthService.java
│       │   │   │   ├── MaterialService.java
│       │   │   │   ├── MovimentacaoService.java
│       │   │   │   └── DashboardService.java
│       │   │   └── dto/              ← Request/Response objects
│       │   │       ├── LoginRequest.java
│       │   │       ├── LoginResponse.java
│       │   │       ├── MaterialRequest.java
│       │   │       ├── MaterialResponse.java
│       │   │       ├── MovimentacaoRequest.java
│       │   │       ├── MovimentacaoResponse.java
│       │   │       ├── DashboardResponse.java
│       │   │       ├── UsuarioResponse.java
│       │   │       ├── RefreshTokenRequest.java
│       │   │       └── ErrorResponse.java
│       │   ├── interfaces/rest/      ← REST Controllers
│       │   │   ├── AuthController.java
│       │   │   ├── MaterialController.java
│       │   │   ├── MovimentacaoController.java
│       │   │   ├── DashboardController.java
│       │   │   └── GlobalExceptionHandler.java
│       │   └── infrastructure/
│       │       ├── config/           ← Spring configs
│       │       │   ├── SecurityConfig.java
│       │       │   ├── OpenApiConfig.java
│       │       │   └── DataSeeder.java
│       │       └── security/         ← JWT implementation
│       │           ├── JwtTokenProvider.java
│       │           ├── JwtAuthenticationFilter.java
│       │           ├── CustomUserDetails.java
│       │           └── UserDetailsServiceImpl.java
│       └── resources/
│           ├── application.yml       ← Configuração Spring
│           └── db/migration/         ← Flyway migrations
│               ├── V1__create_usuario.sql
│               ├── V2__create_material.sql
│               └── V3__create_movimentacao_estoque.sql
│
└── frontend/                         ← Angular 16
    ├── Dockerfile                    ← Multi-stage: Node 18 → Nginx Alpine
    ├── .dockerignore
    ├── nginx.conf                    ← SPA routing + API reverse proxy
    ├── proxy.conf.json               ← Dev proxy (ng serve → backend)
    ├── angular.json
    ├── package.json
    └── src/
        └── app/
            ├── core/                 ← Global services & models
            │   ├── models.ts
            │   ├── services.ts
            │   ├── auth.guard.ts
            │   └── jwt.interceptor.ts
            ├── features/             ← Lazy-loaded feature modules
            │   ├── auth/login/
            │   ├── dashboard/
            │   ├── stock/stock-list/
            │   ├── movements/movement-list/
            │   └── materials/
            │       ├── material-list/
            │       └── material-form/
            ├── app-routing.module.ts
            ├── app.module.ts
            └── app.component.*
```

---

## 📋 Backlog v2 — Próximas Evoluções

### 🔴 Prioridade Alta — Operacional Core

| # | Épico | Feature | Descrição |
|---|-------|---------|-----------|
| 1 | **Compras** | Romaneio de compra | Registro de compra com: fornecedor, peso bruto/tara/líquido, preço/kg, foto da nota. Atualiza estoque automaticamente via movimentação ENTRADA |
| 2 | **Compras** | Cadastro de fornecedores | CRUD de fornecedores com nome, CPF/CNPJ, telefone, endereço |
| 3 | **Vendas** | Registro de venda | Venda com: cliente, materiais/quantidades, preço/kg, NF. Gera movimentação SAIDA automática |
| 4 | **Vendas** | Cadastro de clientes | CRUD de clientes (compradores de sucata) |
| 5 | **Operacional** | Pesagem integrada | Integração com balança (input de peso bruto e tara no registro de compra) |
| 6 | **Operacional** | Registro rápido de movimento | Atalho na home para registrar entrada/saída em 3 toques |

### 🟡 Prioridade Média — Visibilidade e Controle

| # | Épico | Feature | Descrição |
|---|-------|---------|-----------|
| 7 | **Relatórios** | Relatório de entradas/saídas por período | Filtros por material, fornecedor, cliente e período |
| 8 | **Relatórios** | Relatório de posição de estoque | Snapshot do estoque consolidado com valorização |
| 9 | **Relatórios** | Exportação CSV/PDF | Download de relatórios em formato tabular e PDF |
| 10 | **Dashboard** | Gráficos de evolução | Gráfico de estoque ao longo do tempo (line chart) |
| 11 | **Dashboard** | Gráficos de movimentação | Entradas vs. saídas por período (bar chart) |
| 12 | **Dashboard** | Widget de preço médio | Preço médio de compra/venda por material |
| 13 | **Auditoria** | Log de auditoria completo | Registro de todas as ações (CRUD, login, etc.) em tabela de auditoria |
| 14 | **Auditoria** | Consulta de trilha de auditoria | Tela para consultar logs por usuário, entidade e período |

### 🟢 Prioridade Normal — Qualidade e Evolução

| # | Épico | Feature | Descrição |
|---|-------|---------|-----------|
| 15 | **Segurança** | Gestão de usuários via tela | CRUD de usuários pelo Admin (atualmente seed-only) |
| 16 | **Segurança** | Troca de senha | Usuário pode alterar sua própria senha |
| 17 | **Segurança** | Rate limiting na API | Proteção contra brute force no login |
| 18 | **Segurança** | Revogação de refresh tokens | Blacklist de tokens no logout e troca de senha |
| 19 | **CI/CD** | Pipeline CD completo | Deploy automático para staging/produção |
| 20 | **CI/CD** | Build e push de Docker images | Publicar imagens no Docker Hub / ECR / ACR |
| 21 | **CI/CD** | Testes E2E automatizados | Cypress ou Playwright para fluxos críticos |
| 22 | **Operacional** | Notificações de alerta | Push notification / email quando estoque atinge mínimo |
| 23 | **Operacional** | Foto no registro de compra | Upload de imagem da nota/romaneio |
| 24 | **Operacional** | Modo offline | PWA com sync quando reconectar |

### 🔵 Prioridade Baixa — Futuro

| # | Épico | Feature | Descrição |
|---|-------|---------|-----------|
| 25 | **Financeiro** | Contas a pagar (fornecedores) | Controle de pagamentos vinculados a compras |
| 26 | **Financeiro** | Contas a receber (clientes) | Controle de recebíveis vinculados a vendas |
| 27 | **Operacional** | Multi-pátio | Suporte a múltiplos locais de estoque |
| 28 | **Operacional** | Código de barras / QR Code | Leitura de código para identificar material |
| 29 | **Infra** | Kubernetes manifests | Deploy em cluster K8s para produção |
| 30 | **Infra** | Observabilidade | Prometheus + Grafana + logs centralizados |

### Sugestão de Sprints para v2

```
Sprint 1-2:  #1 Romaneio + #2 Fornecedores + #6 Registro rápido
Sprint 3-4:  #3 Vendas + #4 Clientes + #5 Pesagem
Sprint 5:    #7-9 Relatórios
Sprint 6:    #10-12 Dashboard avançado + #13-14 Auditoria
Sprint 7:    #15-18 Segurança
Sprint 8:    #19-21 CI/CD completo + #22-23 Notificações/Upload
```

---

## 📄 Licença

Projeto proprietário. Todos os direitos reservados.

---

<p align="center">
  <sub>Feito com ♻️ para o mercado de reciclagem</sub>
</p>
=======
# Sucata-net
>>>>>>> 75a76ec5791e71f7b763682d1f3fd6854fd0a3ed
