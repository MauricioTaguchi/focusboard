# FocusBoard

Criei o FocusBoard em Java Swing para organizar tarefas por prioridade sem depender de uma conta ou de conexão com a internet. A lista fica no computador. Para trabalhar com ela em uma planilha, basta exportar o CSV.

[Ver a última execução dos testes](https://github.com/MauricioTaguchi/focusboard/actions/workflows/ci.yml) · [Ver um CSV de exemplo](examples/fechamento.csv)

## Como executar

Use o JDK 17 ou superior, Maven 3.9 e um ambiente com interface gráfica. Na pasta do projeto, execute os comandos abaixo. O Maven baixa as dependências na primeira compilação.

```bash
mvn clean verify
java -jar target/focusboard-1.0.0.jar
```

Para abrir a aplicação durante o desenvolvimento, use `mvn compile exec:java`.

## Experimente com três tarefas

Preparei um [exemplo de fechamento mensal](examples/fechamento.csv) com dados fictícios. Se você já tem tarefas cadastradas, use **Export CSV** para guardar uma cópia antes de importar. A importação substitui a lista inteira, inclusive as tarefas ocultas pelos filtros.

1. Clique em **Import CSV** e escolha `examples/fechamento.csv`. A lista terá duas tarefas abertas e uma concluída.
2. Selecione **Active** e procure por `high`. A única tarefa visível será a conferência de dois depósitos de R$ 240.
3. Marque **Done** ou dê um duplo clique no título. A tarefa sai da lista de pendências. Mesmo que a próxima linha ocupe o mesmo lugar, um duplo clique na caixa altera só a tarefa original. Mude para **Completed** e limpe a busca para ver as duas tarefas concluídas.

Os contadores no rodapé consideram a lista completa. Se houver tarefas ocultas por uma busca ou filtro, **Export CSV** pergunta se você quer salvar só as visíveis ou a lista toda.

**Clear Completed** mostra o total de tarefas concluídas e avisa quantas estão ocultas. **Remove** exclui todas as concluídas, inclusive as que estão fora da tela. **Cancel** mantém a lista como está e vem selecionado por padrão.

## Onde ficam os dados

O FocusBoard salva a lista a cada alteração em `~/.focusboard/tasks.tsv` no Linux e macOS ou em `%USERPROFILE%\.focusboard\tasks.tsv` no Windows. O [repositório de tarefas](src/main/java/com/example/focusboard/TaskRepository.java) grava primeiro em um arquivo temporário e usa uma troca atômica quando o sistema de arquivos permite.

O aplicativo mantém a lista no computador. Qualquer pessoa com acesso aos arquivos da sua conta pode ler os títulos. Antes de compartilhar um CSV, confira as tarefas selecionadas. Excluir uma tarefa no aplicativo preserva as cópias já exportadas e os backups. Para remover a lista local inteira, feche todas as janelas e apague o arquivo `tasks.tsv`.

Se aparecer **Unsaved changes**, mantenha a janela aberta. Passe o mouse sobre a mensagem para ver a causa. Use **Retry save** para tentar de novo ou **Export CSV** para guardar uma cópia. Se outra janela tiver gravado uma versão mais recente, exporte suas alterações para outro arquivo e compare as listas antes de importar. Só escolha **Discard and close** se puder descartar as alterações locais.

Se uma linha estiver danificada, o aplicativo informa o erro ao abrir e preserva o arquivo. Faça uma cópia antes de tentar corrigi-lo. Para editar as tarefas em uma planilha, prefira o CSV exportado.

## Como preparar um CSV

A exportação exige um arquivo com extensão `.csv` e pede confirmação para substituir uma cópia existente. O arquivo de trabalho `tasks.tsv` fica protegido.

Salve em UTF-8, com vírgula como separador e o cabeçalho `title,priority,completed`. Use `LOW`, `MEDIUM` ou `HIGH` para a prioridade e `true` ou `false` para a conclusão. Coloque títulos com vírgulas ou quebras de linha entre aspas duplas e duplique as aspas que fazem parte do texto.

O [leitor de CSV](src/main/java/com/example/focusboard/TaskCsvService.java) valida todas as linhas antes de substituir a lista. Se a coluna `completed` contiver `sim`, por exemplo, o aplicativo interrompe a importação e indica a linha a corrigir. Títulos vazios ou com caracteres de controle como NUL e ESC também são recusados. Tabulações e quebras de linha dentro do título são aceitas. Antes de trocar o arquivo local, o aplicativo confere se consegue ler de volta cada título, prioridade e estado de conclusão.

## Testes

Execute `mvn test` para conferir a importação, a gravação e as mudanças de estado da tabela. Os [testes](src/test/java/com/example/focusboard) usam arquivos temporários. Sem uma tela disponível, o Maven pula os testes de interface. Para executar a suíte completa em Linux com Xvfb e xauth, use o mesmo comando da integração contínua.

```bash
xvfb-run -a mvn -Djava.awt.headless=false clean verify
```

O [teste da interface](src/test/java/com/example/focusboard/FocusBoardAppTest.java) reproduz os cliques na tabela e verifica o que ficou gravado. O relatório de cobertura fica em `target/site/jacoco/index.html`.

[Maurício Taguchi](https://github.com/MauricioTaguchi) · [LinkedIn](https://www.linkedin.com/in/mauriciotaguchi/) · [Licença MIT](LICENSE)
