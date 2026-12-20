<div align="center">

# Controle Financeiro · API

**Backend multi tenant de gestão financeira para pequenos negócios**

![Java](https://img.shields.io/badge/Java_17-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring_Boot_3.5-6DB33F?style=for-the-badge&logo=springboot&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL_16-4169E1?style=for-the-badge&logo=postgresql&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-2496ED?style=for-the-badge&logo=docker&logoColor=white)
![Nginx](https://img.shields.io/badge/Nginx-009639?style=for-the-badge&logo=nginx&logoColor=white)

[![CI](https://github.com/eduardo-Ciudad/controle-financeiro-lab/actions/workflows/ci.yml/badge.svg)](https://github.com/eduardo-Ciudad/controle-financeiro-lab/actions/workflows/ci.yml)
![Status](https://img.shields.io/badge/status-em_produção_para_cliente-16A34A?style=flat-square)

[Demo](https://controle-financeiro-lab.vercel.app) · [Frontend](https://github.com/eduardo-Ciudad/controle-financeiro-lab-frontend) · [CiudadLab](https://ciudadlab.com.br)

</div>

<br>

<table align="center">
  <tr>
    <td align="center"><strong>270+</strong><br><sub>testes automatizados</sub></td>
    <td align="center"><strong>20</strong><br><sub>migrations Flyway</sub></td>
    <td align="center"><strong>Append only</strong><br><sub>correção por estorno</sub></td>
    <td align="center"><strong>Multi tenant</strong><br><sub>dados isolados por usuário</sub></td>
  </tr>
</table>

## Sobre

Meu primeiro freelance pago, que depois evoluiu para um sistema multi tenant. Cada usuário se cadastra, verifica o e-mail e tem acesso isolado aos próprios dados. O sistema controla clientes e fornecedores no modelo conta corrente, produtos e estoque, vendas no balcão, contas a pagar e um dashboard de vendas.

**O problema.** O cliente é um revendedor que não conseguia acompanhar quanto entrava e quanto saía do negócio. Ele precisava de um lugar só para vendas, compras de fornecedores e estoque, com um saldo em que pudesse confiar.

## Funcionalidades

| Área | O que faz |
|---|---|
| **Clientes** | Cadastro, lançamentos no modelo conta corrente, extrato agrupado por mês, resumo por cliente e reativação |
| **Vendas no balcão** | Cliente de balcão por usuário, venda com baixa automática no estoque e pagamento vinculado à venda |
| **Fornecedores** | Cadastro, compras com preço unitário por operação, pagamentos vinculados à compra e documento único por conta |
| **Produtos** | Catálogo com preço de custo e de venda, resumo por produto e reativação |
| **Estoque** | Entradas, saídas e ajustes com motivo (contagem, avaria, brinde, uso interno), estoque mínimo, situação (sem estoque, baixo, ok), cobertura em dias e valor total |
| **Contas a pagar** | Contas únicas, parceladas ou mensais, por categoria, com pagar e desfazer pagamento, painel e lista de vencidas |
| **Dashboard** | Vendas do mês, resumo diário e mensal e navegação por todo o histórico |
| **Autenticação** | Registro com verificação de e-mail, login JWT, alteração de senha confirmada por e-mail e recuperação de senha |

## Decisões técnicas

**Multi tenant por usuário.** Todas as tabelas têm `usuario_id`, e todas as consultas filtram pelo usuário autenticado via `UsuarioAutenticadoService`. A posse do registro é atribuída no construtor, nunca por setter, para não haver transferência acidental de dados entre contas.

**Ledger append only.** Lançamentos nunca são editados nem apagados. Uma correção entra como estorno, um novo lançamento inverso, e o histórico fica rastreável do começo ao fim.

**Saldo sempre calculado.** O saldo é a soma dos lançamentos, nunca um campo guardado. Não existe como saldo e histórico ficarem diferentes.

**Estoque com leitura de negócio.** A situação do produto e a cobertura em dias (quantidade dividida pela média vendida nos últimos 30 dias) são calculadas em classes de domínio puras, testadas sem banco.

**Package by feature.** Cada domínio (cliente, fornecedor, produto, estoque, pessoal, saldo) é um pacote com controller, service, repository e DTOs próprios.

**Segurança nos fluxos de senha.** Tokens de alteração e de reset ficam numa tabela própria, com expiração de 1 hora e uso único. A nova senha só vale depois do clique no e-mail. O "esqueci minha senha" responde 200 sempre, para não revelar quais e-mails estão cadastrados, e os endpoints de autenticação têm rate limit por IP com Caffeine.

## Arquitetura

```mermaid
flowchart LR
    FE[Frontend<br>Vercel] -->|HTTPS| NG[Nginx + Certbot]
    NG --> API[API Spring Boot<br>Docker na VPS]
    API --> DB[(PostgreSQL 16)]
    API --> SM[Gmail SMTP<br>envio assíncrono]
```

```
src/main/java/com/eduardo/financialcontrol
├── auth         Registro, login, verificação de e-mail e fluxos de senha
├── cliente      Clientes, cliente de balcão e lançamentos
├── fornecedor   Fornecedores e lançamentos de compra
├── lancamento   Lançamentos gerais e vendas
├── produto      Catálogo com custo e venda
├── estoque      Movimentações, ajustes, situação e cobertura
├── pessoal      Contas a pagar, grupos parcelados e mensais
├── saldo        Dashboard, extrato e resumos
├── email        Envio assíncrono
├── config       CORS, OpenAPI, rate limit
├── security     JWT, filtro e usuário autenticado
└── shared       Tratamento global de erros
```

## Stack

| Camada | Tecnologias |
|---|---|
| Base | Java 17, Spring Boot 3.5, Spring Security, Spring Data JPA |
| Dados | PostgreSQL 16, Flyway (20 migrations) |
| Segurança | JJWT, BCrypt, Bucket4j, Caffeine |
| E-mail | Spring Mail com Gmail SMTP e `@Async` |
| Documentação | Springdoc OpenAPI |
| Qualidade | JUnit 5, Mockito, AssertJ, GitHub Actions |
| Infra | Docker multi stage com usuário não root, Nginx, Let's Encrypt, VPS |

## Como rodar

**Com Docker**

```bash
git clone https://github.com/eduardo-Ciudad/controle-financeiro-lab.git
cd controle-financeiro-lab
docker compose up -d --build
```

**Sem Docker** (Java 17 e PostgreSQL com o banco `controlefinanceiro_lab`)

```bash
./mvnw spring-boot:run
```

A documentação interativa fica em `/swagger-ui.html` com a aplicação rodando.

<details>
<summary><strong>Variáveis de ambiente</strong></summary>

<br>

| Variável | Descrição |
|---|---|
| `SPRING_DATASOURCE_URL` | URL de conexão do PostgreSQL |
| `SPRING_DATASOURCE_USERNAME` | Usuário do banco |
| `SPRING_DATASOURCE_PASSWORD` | Senha do banco |
| `JWT_SECRET` | Chave de assinatura dos tokens (mínimo de 32 caracteres) |
| `CORS_ORIGINS` | Origens permitidas, separadas por vírgula |
| `MAIL_USERNAME` | Conta Gmail usada no envio |
| `MAIL_PASSWORD` | Senha de app do Gmail |
| `APP_FRONTEND_URL` | URL do frontend, usada nos links dos e-mails |

</details>

<details>
<summary><strong>Endpoints principais</strong></summary>

<br>

| Área | Rotas |
|---|---|
| Autenticação | `POST /auth/register`, `/auth/login`, `/auth/reenviar-verificacao`, `/auth/alterar-senha`, `/auth/esqueci-senha`, `/auth/resetar-senha` · `GET /auth/verificar`, `/auth/confirmar-alteracao-senha` |
| Clientes | CRUD em `/clientes` |
| Fornecedores | CRUD em `/fornecedores`, `GET /fornecedores/resumo`, `GET /fornecedores/{id}/resumo`, `POST /fornecedores/{id}/reativar` |
| Produtos | CRUD em `/produtos`, `GET /produtos/resumo`, `GET /produtos/{id}/resumo`, `POST /produtos/{id}/reativar` |
| Estoque | `GET /produtos/{id}/estoque`, `GET /produtos/{id}/movimentacoes`, `POST /produtos/{id}/estoque/ajustes`, `GET /produtos/estoque/valor-total` |
| Lançamentos | `/lancamentos`, `/lancamentos-fornecedor`, `GET /lancamentos/resumo-mensal` |
| Contas a pagar | `/pessoal`, `POST /pessoal/parcelamentos`, `GET /pessoal/resumo`, `/pessoal/painel`, `/pessoal/vencidas` · `PATCH /pessoal/{id}/pagar`, `/pessoal/{id}/desfazer-pagamento` |
| Saldo e extrato | `/saldo`, `/extrato` |
| Dashboard | `GET /dashboard`, `/dashboard/resumo-diario`, `/dashboard/resumo-mes` |

</details>

## Testes

```bash
./mvnw test
```

São mais de 270 testes em 24 classes, cobrindo autenticação e fluxos de senha, clientes, vendas no balcão, fornecedores, produtos, estoque (situação, cobertura, extrato e ajustes), lançamentos, contas a pagar e cálculo de saldo. O CI no GitHub Actions roda a suíte contra um PostgreSQL 16 a cada push e pull request na `main`.

<br>

<div align="center">

Feito por **Eduardo** na [CiudadLab](https://ciudadlab.com.br) · [LinkedIn](https://www.linkedin.com/in/eduardociudadf) · [GitHub](https://github.com/eduardo-Ciudad)

</div>
