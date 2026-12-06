# FlixView — Importador de Catálogo

**Módulo de Leitura e Persistência de Dados | Projeto — Grupo 3 | São Paulo Tech School (SPTech)**

O Importador Java é responsável por processar os dados do catálogo de filmes e séries do FlixView, realizando a leitura de planilhas Excel e a persistência das informações no banco de dados MySQL.

A aplicação utiliza Apache POI para processar os arquivos `.xlsx`, JDBC para integração com o banco de dados e AWS SDK para obter diretamente do Amazon S3 a planilha utilizada na importação.

Após concluir o processamento, o importador envia um evento para a API Node.js do FlixView, que fica responsável por registrar as notificações destinadas aos usuários. O envio dos e-mails é realizado separadamente pelo serviço JavaMail.

## Tecnologias e bibliotecas

| Tecnologia | Utilização |
|---|---|
| Java 26 | Linguagem utilizada no desenvolvimento do importador. |
| Apache POI | Leitura e processamento de arquivos Excel. |
| JDBC / Spring JDBC | Integração e persistência dos dados no MySQL. |
| MySQL | Banco de dados da aplicação. |
| AWS SDK for Java | Download da planilha armazenada no Amazon S3. |
| Maven | Gerenciamento de dependências e geração do JAR. |
| Docker | Empacotamento e execução do importador em container. |

## Funcionalidades

- **Download do catálogo:** obtenção da planilha Excel diretamente do Amazon S3.
- **Leitura de arquivos Excel:** processamento das abas de filmes e séries utilizando Apache POI.
- **Mapeamento de dados:** conversão dos registros da planilha em objetos Java.
- **Persistência no banco:** inserção dos títulos e seus relacionamentos utilizando JDBC.
- **Prevenção de duplicidades:** verificação da existência dos títulos antes de realizar novas inserções.
- **Registro de logs:** armazenamento das informações de execução e erros no banco de dados.
- **Notificações por eventos:** comunicação com a API Node.js após o processamento, informando sucesso ou falha na importação.

## Arquitetura de execução

O importador funciona como um processo batch, executado sob demanda, e não como um serviço que precisa permanecer ativo continuamente.

O fluxo de processamento é:

1. **Inicialização:** conexão com o banco de dados MySQL.
2. **Download:** obtenção da planilha `flixview_catalogo_completo.xlsx` no bucket `s3-flixview-bd`.
3. **Leitura dos filmes:** processamento da aba correspondente aos filmes.
4. **Leitura das séries:** processamento da aba correspondente às séries.
5. **Persistência:** inserção dos registros e relacionamentos no MySQL.
6. **Notificação:** envio de um evento HTTP para a API Node.js, indicando o resultado do processamento.
7. **Finalização:** remoção do arquivo Excel temporário utilizado durante a importação.

O download da planilha é realizado uma única vez por execução, sendo o mesmo arquivo utilizado no processamento de filmes e séries.

### Integração com notificações

O importador não realiza envio de e-mails diretamente e não possui integração com Slack.

Após o processamento, a aplicação envia um evento para a API Node.js por meio da rota:

`POST /dashboard/notificacoes/eventos`

Os eventos enviados são:

| Evento | Descrição |
|---|---|
| `PROCESSAMENTO_CONCLUIDO` | Importação concluída com sucesso. |
| `FALHA_PROCESSAMENTO` | Falha durante o processamento do catálogo. |

A API Node.js valida o evento e registra as notificações dos usuários na tabela `dashboard_notification_outbox`, respeitando suas preferências de notificação.

O serviço JavaMail é responsável por consultar essa fila e realizar o envio dos e-mails.

## Configuração do ambiente

O importador utiliza variáveis de ambiente para configurar as conexões e integrações externas.

| Variável | Obrigatória | Descrição |
|---|---|---|
| `DB_URL` | Não | URL JDBC do MySQL. Caso não seja informada, utiliza `jdbc:mysql://localhost:3306/flixview`. |
| `DB_USER` | Sim | Usuário do banco de dados. |
| `DB_PASSWORD` | Sim | Senha do banco de dados. |
| `FLIXVIEW_NOTIFICATION_EVENT_URL` | Sim | URL completa da rota de eventos da API Node.js. |
| `FLIXVIEW_NOTIFICATION_EVENT_SECRET` | Sim | Segredo compartilhado para autenticação dos eventos. |

Em ambiente Docker Compose, a variável `DB_URL` deve utilizar o nome do serviço MySQL como endereço do banco, em vez de `localhost`.

As credenciais da AWS são obtidas por meio da cadeia padrão de credenciais do AWS SDK. Na EC2, recomenda-se utilizar uma IAM Role com as permissões necessárias para acessar o objeto no S3.

Não armazene senhas, tokens, segredos ou credenciais AWS diretamente no código-fonte, Dockerfile ou arquivos versionados.

## Banco de dados

O projeto utiliza MySQL para armazenar as informações dos títulos e seus relacionamentos.

Entre as principais tabelas utilizadas pelo importador estão:

- **titulo:** armazena as informações dos filmes e séries.
- **genero:** mantém os gêneros disponíveis no banco.
- **titulo_genero:** estabelece o relacionamento entre títulos e gêneros.
- **log_Java:** armazena os registros de execução e erros do importador.

A estrutura do banco deve estar previamente criada e compatível com os comandos SQL utilizados pelas classes responsáveis pela persistência.

A tabela `dashboard_notification_outbox` pertence ao fluxo de notificações gerenciado pela aplicação Node.js. O importador não acessa essa tabela diretamente.

## Amazon S3

O arquivo utilizado na importação é armazenado no Amazon S3.

| Propriedade | Valor |
|---|---|
| Bucket | `s3-flixview-bd` |
| Arquivo | `flixview_catalogo_completo.xlsx` |
| Região | `us-east-1` |

O importador realiza o download diretamente do S3 por meio do AWS SDK, sem depender de upload ou transferência intermediária pelo backend Node.js.

Após a utilização, o arquivo temporário é removido pelo próprio processo Java.

## Compilação e execução local

### Pré-requisitos

- JDK 26 instalado e configurado.
- Maven instalado e configurado.
- Banco de dados MySQL disponível.
- Estrutura de tabelas previamente criada.
- Planilha Excel disponível no bucket S3.
- Permissões AWS para acessar o objeto.
- API Node.js disponível para receber os eventos.

### 1. Clone o repositório

```bash
git clone <URL_DO_REPOSITORIO>
cd java-apache-poi
```

### 2. Configure as variáveis de ambiente

No PowerShell, defina as variáveis para a sessão atual:

```powershell
$env:DB_USER = "<usuario>"
$env:DB_PASSWORD = "<senha>"
$env:DB_URL = "jdbc:mysql://localhost:3306/flixview"
$env:FLIXVIEW_NOTIFICATION_EVENT_URL = "<URL_DA_API>"
$env:FLIXVIEW_NOTIFICATION_EVENT_SECRET = "<SEGREDO_COMPARTILHADO>"
```

### 3. Compile o projeto

Na raiz do repositório, execute:

```bash
mvn clean package
```

O Maven realizará a compilação e gerará o JAR com as dependências necessárias.

O arquivo será disponibilizado em:

```text
target/FlixView.jar
```

### 4. Execute o importador

```bash
java -jar target/FlixView.jar
```

## Conteinerização com Docker

O projeto possui um Dockerfile para gerar uma imagem de execução do importador utilizando o Java Runtime 26.

O container não possui banco de dados próprio, não expõe portas e não permanece ativo após concluir o processamento.

### 1. Gere o JAR

Antes de construir a imagem, execute:

```bash
mvn clean package
```

### 2. Construa a imagem

Na raiz do repositório, execute:

```bash
docker build -t flixview-poi .
```

### 3. Execução com Docker Compose

O importador foi planejado para ser executado sob demanda, utilizando a infraestrutura compartilhada do Docker Compose.

Exemplo de execução:

```bash
docker compose run --rm poi-importer
```

As variáveis de ambiente, a conexão com o MySQL e as permissões de acesso ao S3 devem ser configuradas na infraestrutura de execução.

O serviço não precisa publicar portas nem permanecer em execução após a importação.

## Tratamento de erros

Durante a execução, o importador registra informações sobre as etapas do processamento.

Em caso de falha, o processo:

- Registra o erro no console e no banco de dados, quando a conexão estiver disponível.
- Tenta enviar um evento `FALHA_PROCESSAMENTO` para a API Node.js.
- Remove o arquivo temporário, quando existente.
- Finaliza com código de saída diferente de zero.

Caso a API de notificações esteja indisponível, o erro de comunicação é registrado no console, sem substituir o resultado da importação.

## Equipe

**Projeto — Grupo 3 | São Paulo Tech School (SPTech)**

| Integrante | RA |
|---|---|
| Beatriz Reis | 01261094 |
| Gustavo de Souza | 01261071 |
| Jefferson Watabe | 01261036 |
| Miguel Carvalho | 01261101 |
| Nicolas Augusto | 01261014 |
| Sabrina Toledo | 01261004 |

## Licença

Consulte o arquivo `LICENSE` presente no repositório principal para conhecer os termos de utilização e distribuição do projeto.

O projeto utiliza dados provenientes da TMDB API, mas não é endossado nem certificado pela TMDB.