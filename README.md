# FocusBoard

Gerenciador desktop de tarefas em Java Swing, offline-first, com busca, filtros, persistência local e importação/exportação CSV.

[![CI](https://github.com/MauricioTaguchi/focusboard/actions/workflows/ci.yml/badge.svg)](https://github.com/MauricioTaguchi/focusboard/actions/workflows/ci.yml)

![Prévia do FocusBoard](docs/preview.svg)

## Funcionalidades

- criar, concluir e excluir tarefas;
- filtrar por ativas/concluídas e buscar por título ou prioridade;
- visualizar contadores em tempo real;
- salvar automaticamente em UTF-8 por troca atômica de arquivo;
- importar e exportar CSV, incluindo títulos com vírgulas e aspas;
- funcionar totalmente offline, sem conta e sem telemetria.

## Decisões técnicas

```mermaid
flowchart LR
    UI[Java Swing UI] --> Model[TaskTableModel]
    Model --> Domain[Task + Priority]
    Model --> Repo[TaskRepository]
    Repo --> Local[(tasks.tsv)]
    UI --> CSV[TaskCsvService]
```

O `TaskTableModel` concentra filtros e estado visível; o repositório grava primeiro em um arquivo temporário e então substitui o arquivo definitivo. Essa estratégia reduz o risco de corrupção caso o processo seja interrompido durante a escrita.

## Executar

Requer Java 17.

```bash
mvn clean package
java -jar target/focusboard-1.0.0.jar
```

Durante desenvolvimento:

```bash
mvn exec:java
```

Os dados ficam em `%USERPROFILE%\.focusboard\tasks.tsv` no Windows ou `~/.focusboard/tasks.tsv` em Linux/macOS.

## Testes

```bash
mvn verify
```

A suíte cobre domínio da tabela, busca/filtros, persistência Unicode e round-trip CSV. O GitHub Actions publica o JAR como artefato; tags `v*` geram uma Release automaticamente.

## Estrutura

```text
src/main/java/com/example/focusboard/
├── FocusBoardApp.java
├── Task.java
├── TaskTableModel.java
├── TaskRepository.java
└── TaskCsvService.java
```

## Roadmap consciente

Datas de vencimento, ordenação configurável e instalador nativo são próximas evoluções úteis. Sincronização em nuvem foi deixada fora do escopo para preservar a proposta offline-first e a privacidade local.

## Autor

**Mauricio Taguchi** · [LinkedIn](https://www.linkedin.com/in/mauriciotaguchi/) · [GitHub](https://github.com/MauricioTaguchi)
