# FlixView — Importador de Catálogo

**Módulo de Leitura e Persistência de Dados | Projeto — Grupo 3 | São Paulo Tech School (SPTech)**

O Importador Java é um módulo do projeto FlixView, desenvolvido para automatizar a leitura e a inserção de informações sobre filmes e séries no banco de dados da aplicação.

A ferramenta utiliza a biblioteca Apache POI para realizar a leitura de arquivos Excel (.xlsx), organizados em abas distintas para filmes e séries. Após a leitura, os registros são convertidos em objetos Java e encaminhados para persistência no banco de dados MySQL por meio de JDBC.

O módulo permite automatizar a carga inicial do catálogo, reduzindo a necessidade de inserção manual dos registros e contribuindo para a organização e integridade das informações armazenadas.

## 🛠️ Tecnologias e bibliotecas

| Tecnologia | Utilização |
| --- | --- |
| <img align="center" alt="Java" height="30" width="40" src="https://github.com/devicons/devicon/blob/master/icons/java/java-original.svg"> Java 26 | Linguagem utilizada no desenvolvimento do importador. |
| <img align="center" alt="ApachePoi" height="30" width="40" src="https://github.com/devicons/devicon/blob/master/icons/apache/apache-original.svg"> Apache POI  | Leitura e processamento de arquivos Excel (.xlsx). |
| <img align="center" alt="Java" height="30" width="40" src="https://github.com/devicons/devicon/blob/master/icons/java/java-original.svg"> JDBC  | Integração e comunicação com o banco de dados. |
| <img align="center" alt="MySQL" height="30" width="40" src="https://github.com/devicons/devicon/blob/master/icons/mysql/mysql-original-wordmark.svg"> MySQL | Banco de dados utilizado para armazenamento dos títulos e gêneros. |

## ✨ Funcionalidades

- **Leitura de arquivos Excel:** processamento de planilhas .xlsx utilizando Apache POI.
- **Mapeamento de dados:** conversão dos registros da planilha em objetos Java por meio da classe Titulos.
- **Persistência no banco de dados:** inserção dos títulos utilizando a biblioteca JDBC.
- **Relacionamento de gêneros:**  identificação dos gêneros cadastrados e associação aos respectivos títulos por meio da tabela intermediária.
- **Prevenção de duplicidades:** verificação da existência do título no banco antes de realizar uma nova inserção.

## 🚀 Como executar o conversor

### Pré-requisitos

- JDK 26 instalado e configurado.
- Maven instalado e configurado.
- Banco de dados MYSQL configurado.
- Estrutura de tabelas necessária para armazenar os títulos e seus gêneros.
- Arquivo Excel disponível no caminho esperado pela aplicação.

### 1. Instale as dependências

No terminal, execute:

```bash
git clone <URL_DO_REPOSITORIO>
cd LeitorJava
```

### 2. Prepare o banco de dados

Certifique-se de que o MySQL esteja em execução e que o banco de dados esteja criado.

A aplicação utiliza as tabelas responsáveis pelo armazenamento dos títulos, gêneros e seus respectivos relacionamentos.

Antes de executar o importador, verifique se a estrutura do banco está compatível com os comandos SQL utilizados pela aplicação.

### 3. Configure o banco de dados e as notificações Slack

Configure estas variáveis no ambiente em que o importador será executado:

| Variável | Obrigatória | Padrão / finalidade |
| --- | --- | --- |
| `DB_URL` | Não | `jdbc:mysql://localhost:3306/flixview` |
| `DB_USER` | Sim | Usuário do MySQL |
| `DB_PASSWORD` | Sim | Senha do MySQL |
| `SLACK_WEBHOOK_URL` | Não | URL privada do Incoming Webhook. Se ausente, a importação segue sem notificações. |

No PowerShell, defina-as somente para a sessão atual antes de executar:

```powershell
$env:DB_USER = "<usuario>"
$env:DB_PASSWORD = "<senha>"
$env:SLACK_WEBHOOK_URL = "<URL privada do Incoming Webhook>"
```

Não salve credenciais ou a URL do webhook no código, no README ou no Git. Uma credencial MySQL estava anteriormente escrita em `DBConnectionProvider`; ela foi removida do código. Como já esteve exposta no repositório, troque essa senha no MySQL e atualize o ambiente local. Remover o valor do arquivo atual não o apaga do histórico Git.

As notificações são enviadas somente após a inserção de um título novo e seus relacionamentos. Duplicatas não geram mensagens. Falhas, respostas inválidas ou ausência de configuração do Slack são registradas no console e não interrompem a importação.

### Fila de notificações para inserções diretas no MySQL

O banco possui uma única tabela de títulos: `titulo`, cuja chave primária é `idTitulo`. Filmes e séries são distinguidos pelos campos existentes `episodes` e `seasons`: quando pelo menos um deles possui valor, o registro é tratado como série. O importador também persiste esses campos para que a trigger classifique corretamente séries importadas da planilha.

Antes de iniciar o Java, aplique uma vez a migração no banco `flixview`, usando um cliente MySQL conectado com permissão para criar tabela e trigger. Execute na raiz de `java-apache-poi`:

```bash
mysql --user="$DB_USER" --password flixview < src/main/resources/sql/notification_outbox.sql
```

A trigger `AFTER INSERT` grava a notificação em `notification_outbox` na mesma transação do título. Ela não chama serviços externos. O worker Java consulta a fila a cada cinco segundos, reivindica cada evento com lease, e marca `SENT` somente após a confirmação `ok` do Slack. Em falhas, mantém o evento como `PENDING` e tenta novamente após 30 segundos. Se o processo cair enquanto envia, um evento `PROCESSING` volta a ser elegível quando seu lease de 60 segundos expira. Eventos enviados permanecem na tabela e não são reprocessados após reinicialização.

Incoming Webhooks não oferecem uma chave de idempotência: se o Slack aceitar a mensagem e o processo cair antes de gravar `SENT`, uma retentativa pode ocasionalmente duplicá-la. O lease evita que duas instâncias processem simultaneamente a mesma linha durante uma operação normal, mas não elimina essa janela.

Configure o Incoming Webhook do workspace para o canal `#flixview-alertas`; o webhook deve apontar para esse canal no Slack.

O worker é iniciado junto com a importação e mantém o processo Java ativo após a leitura dos arquivos. Para manter o monitoramento, deixe esse processo/JAR em execução; em um servidor, use o gerenciador de serviços do sistema (por exemplo, systemd ou Windows Service) para iniciar e reiniciar o processo. Configure `SLACK_WEBHOOK_URL`, `DB_USER` e `DB_PASSWORD` no ambiente desse serviço, sem colocar os valores no comando ou em arquivos versionados.

### Teste manual da fila

Depois de aplicar a migração e iniciar o JAR com o webhook configurado, use IDs que ainda não existam (`idTitulo` é a chave primária). Estes exemplos inserem somente as colunas existentes no DDL; os demais campos aceitam `NULL`.

Verifique primeiro que os IDs de teste estão livres:

```sql
SELECT idTitulo FROM titulo WHERE idTitulo IN (2147483000, 2147483001);
```

Insira um filme diretamente:

```sql
INSERT INTO titulo (idTitulo, title, release_date)
VALUES (2147483000, 'Teste Outbox - Filme', '2020-01-02');
```

Insira uma série diretamente, indicando temporadas/episódios:

```sql
INSERT INTO titulo (idTitulo, title, release_date, episodes, seasons)
VALUES (2147483001, 'Teste Outbox - Série', '2021-03-04', 8, 1);
```

Confirme o tipo e o estado das notificações:

```sql
SELECT id, title_id, title, title_type, status, attempt_count, created_at, sent_at, last_error
FROM notification_outbox
WHERE title_id IN (2147483000, 2147483001)
ORDER BY id;
```

Após `SENT`, aguarde pelo menos mais dois ciclos de verificação e consulte novamente: as linhas devem continuar `SENT` e o Slack não deve receber outra mensagem. Para testar uma falha, interrompa temporariamente a conectividade do processo Java com Slack, insira um título com outro ID livre e consulte a fila: após a tentativa falha, o estado deve voltar a `PENDING`, com `attempt_count` incrementado e `last_error` preenchido. Restaure a conectividade e confirme que a linha passa a `SENT`. Esses testes manuais dependem do MySQL, do Slack e do processo Java configurados no ambiente.


### 4. Disponibilize a planilha Excel no S3

![Status](https://img.shields.io/badge/Status-Desenvolvimento-yellow?style=for-the-badge)

### 5. Compile e gere o JAR

Na raiz do projeto, execute:
```bash
mvn clean package 
```
Ou apenas:
```bash
mvn package 
```

O Maven realizará a compilação da aplicação e gerará o arquivo executável .jar, incluindo suas dependências.

O arquivo será disponibilizado em:
```bash
target/FlixView.jar
```

### 5. Compile e gere o JAR
```bash
java -jar target/FlixView.jar
```

## Processo de importação

O processo de importação é dividido em etapas, respeitando as responsabilidades de cada componente da aplicação.

A aplicação iniciará o processo de conexão com o banco de dados e, em seguida, realizará a importação dos catálogos de filmes e séries.

**1.** Inicialização: a classe Main inicia a aplicação e estabelece a conexão com o banco de dados.

**2.** Leitura dos filmes: a classe LerFilmes processa a aba correspondente aos filmes na planilha Excel.

**3.** Leitura das séries: a classe LerSeries processa a aba correspondente às séries.

**4.** Mapeamento dos registros: os dados de cada linha são utilizados para criar objetos da classe Titulos.

**5.** Validação e persistência: a classe InserirTituloJDBC verifica a existência do título e realiza sua inserção no banco, quando necessário.

**6.** Relacionamento de gêneros: os gêneros dos títulos são identificados e associados por meio da tabela intermediária titulo_genero.

Observação: para executar o arquivo .jar, é necessário possuir uma versão do Java compatível com a versão utilizada na compilação. Não é necessário instalar o Maven na máquina apenas para executar o JAR.

## 🗄️ Banco de dados

O projeto utiliza o MySQL para armazenar as informações importadas da planilha.

Entre as principais tabelas utilizadas pelo processo estão:

- **titulo:** armazena as informações dos filmes e séries.
- **genero:** mantém os gêneros disponíveis no banco de dados.
- **titulo_genero:** estabelece o relacionamento entre títulos e gêneros.

O relacionamento entre títulos e gêneros utiliza uma tabela intermediária, permitindo associar vários gêneros a um mesmo título e reutilizar os gêneros em diferentes registros.

A identificação dos títulos utiliza o identificador proveniente da TMDB como chave primária no banco de dados.

## ⚠️ Observações importantes

- A execução depende de uma instância MySQL disponível e corretamente configurada.
- O arquivo Excel deve respeitar a estrutura esperada pelas classes responsáveis pela leitura, caso contrário, será necessário modificações nas classes para que haja funcionamento com estruturas diferentes.
- O JAR gerado pelo Maven inclui as dependências da aplicação, mas não inclui o banco de dados MySQL nem a planilha Excel.
- A importação depende da existência prévia das tabelas e dos gêneros necessários no banco de dados.
- O projeto utiliza informações provenientes do catálogo da TMDB API, mas não é endossado nem certificado pela TMDB.

## 👥 Equipe

**Projeto — Grupo 3 | São Paulo Tech School (SPTech)**

| Integrante | RA |
| --- | --- |
| Beatriz Reis | 01261094 |
| Gustavo de Souza | 01261071 |
| Jefferson Watabe | 01261036 |
| Miguel Carvalho | 01261101 |
| Nicolas Augusto | 01261014 |
| Sabrina Toledo | 01261004 |

## 📄 Licença

Consulte o arquivo `LICENSE` presente no repositório principal para conhecer os termos de utilização e distribuição do projeto.
