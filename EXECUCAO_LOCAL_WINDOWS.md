# Execução Local do SUCATA.net no Windows (Sem Docker)

Este guia detalha como preparar o ambiente e rodar o projeto de forma nativa na sua máquina Windows, cobrindo backend, frontend e banco de dados.

## 1. Pré-requisitos
Para rodar a aplicação localmente no Windows sem o Docker, você precisará ter instalado no seu sistema:

- **Java Development Kit (JDK) 17**: Requerido pelo Spring Boot 3.x.
- **Apache Maven**: não precisa instalar. O backend inclui o Maven Wrapper (`mvnw.cmd`), que baixa o Maven 3.9.9 automaticamente na primeira execução. Basta ter o JDK 17 com a variável `JAVA_HOME` apontando para ele.
- **Node.js**: Versão 18 LTS ou 20 LTS (recomendável para Angular 16+).
- **MySQL Server (8.0+)**: O banco de dados da aplicação. Recomenda-se também instalar o MySQL Workbench para facilitar a administração caso deseje uma interface gráfica.

## 2. Configuração do MySQL Local e Migrations
O backend utiliza o banco de dados chamado `sucatanet`. 

### Como criar o banco de dados
1. Abra seu terminal, **MySQL Command Line Client** ou **MySQL Workbench** e faça login como usuário `root` do MySQL.
2. Execute o comando SQL para criar o banco de dados vazio:
   ```sql
   CREATE DATABASE sucatanet CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
   ```

> [!NOTE]
> Você **não precisa rodar os arquivos SQL de migrations manualmente**. O backend utiliza o **Flyway**, que detectará o banco de dados recém-criado e vai executar todas as *migrations* (criando tabelas como `usuario`, `material`, `movimentacao_estoque`) automaticamente durante a inicialização.

## 3. Variáveis e Configuração do Backend
O backend está configurado no `application.yml` para buscar variáveis do sistema. Caso elas não existam, já há valores padrão (fallback) definidos na aplicação.

**Variáveis padrão importantes para conhecimento:**
- `DB_HOST`: `localhost`
- `DB_PORT`: `3306`
- `DB_NAME`: `sucatanet`
- `DB_USER`: `root`
- `DB_PASS`: `root`
- `SERVER_PORT`: `8080`
- `JWT_SECRET`: `sucatanet-mvp-secret-key-change-in-production-minimum-32-chars`

**O que posso precisar ajustar?**
Se o usuário ou a senha do seu MySQL instalado localmente forem diferentes de `root`, você poderá configurar temporariamente na própria janela do PowerShell, logo antes de rodar o comando da aplicação (conforme o Passo a Passo abaixo).

## 4. Configuração do Frontend (Angular)
Na camada Angular, o framework utiliza um arquivo de desenvolvimento chamado `proxy.conf.json`. Ele foi configurado para bater na rota `/api` do seu backend que estará rodando localmente em `http://localhost:8080`.

Desta forma, você **não precisará alterar nada** nas configurações do ambiente de desenvolvimento no código frontend. O servidor de desenvolvimento cuidará de tudo e roteará corretamente as chamadas para não haver problemas de CORS.

## 5. Como testar o login localmente
O projeto conta com um script automatizado `DataSeeder` (em Java) que roda automaticamente a cada vez que backend sobe, criando os usuários iniciais de sistema caso não encontre nenhum no banco.

Você pode fazer o seu primeiro login na aplicação utilizando:

| Perfil | Usuário (`login`) | Senha |
| --- | --- | --- |
| **Administrador** | `admin` | `Admin@2024Sucata` |
| **Operador** | `operador` | `Operador@2024Net` |

## 6. Passo a Passo Completo (Comandos em Ordem)
Aqui está a sequência exata de comandos que você deve executar no seu computador para colocar a aplicação de pé no Windows (presumindo que Java, Maven, Node e MySQL já estejam instalados e configurados no PATH).

### Passo 1: Iniciar o Backend
Abra o **PowerShell**, navegue para a pasta oficial do backup e rode o Spring Boot.

```powershell
# 1. Entre na pasta correspondente
cd C:\caminho\para\sucata-net\backend

# 2. Defina as credenciais do banco ANTES de rodar (apenas se a sua senha ou usuário do MySQL NÃO forem 'root')
$env:DB_PASS="sua_senha_secreta_aqui"
$env:DB_USER="seu_usuario_aqui"

# 3. Compile e rode o servidor usando o Maven Wrapper
.\mvnw.cmd spring-boot:run
```
> [!TIP]
> **Aguarde o final do log.** Quando aparecerem as linhas conectando no MySQL e inicializando na porta `8080`, deixe esta janela aberta.

### Passo 2: Iniciar o Frontend
Com a tela do Spring Boot aberta e inicializado com sucesso, abra uma **nova janela do PowerShell** e vá para o frontend.

```powershell
# 1. Entre na pasta correspondente
cd C:\caminho\para\sucata-net\frontend

# 2. Instale os pacotes e dependências listadas no package.json (só precisa ser feito 1 vez neste projeto)
npm install

# 3. Suba o servidor de desenvolvimento do Angular
npm start
```

> [!TIP]
> **Pronto!** O console indicará assim que o build for concluído com sucesso. Agora, acesse no navegador: [http://localhost:4200](http://localhost:4200) e utilize o login de administrador (`admin` / `Admin@2024Sucata`).
