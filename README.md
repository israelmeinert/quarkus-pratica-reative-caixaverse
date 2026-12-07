# CaixaVerse · Logística em Florianópolis

Laboratório de Quarkus 3.33.5 em JVM. Cadastre entregas, acompanhe as esperas no geocoder e no H2 e reserve os veículos do CD. O mesmo JSON atravessa todas as etapas.

## Rodar a aula

Use um **JDK 21**, com `java` no PATH e `JAVA_HOME` apontando para o JDK. O wrapper baixa Maven 3.9.11 e as dependências no primeiro build. Git e curl são usados no roteiro. Python 3 é necessário apenas para a medição. Execute os comandos na raiz deste repositório. No Windows, use um checkout em unidade local e PowerShell.

| Ação | Linux ou macOS | PowerShell |
|---|---|---|
| Conferir o Java | `java -version` | `java -version` |
| Começar pela base | `git switch main` | `git switch main` |
| Iniciar em desenvolvimento | `./mvnw quarkus:dev` | `.\mvnw.cmd quarkus:dev` |
| Testar e empacotar | `./mvnw verify` | `.\mvnw.cmd verify` |
| Executar o pacote | `java -jar target/quarkus-app/quarkus-run.jar` | `java -jar target/quarkus-app/quarkus-run.jar` |

Use outro terminal para os pedidos. Encerre o servidor com Ctrl+C antes de trocar de branch ou iniciar outra JVM na mesma porta. O pacote precisa de toda a pasta `target/quarkus-app/`. O aplicativo escuta em loopback, porta 8080. O H2 embutido usa bancos em memória distintos para desenvolvimento, testes e pacote. Cada processo recria o esquema, o CD Florianópolis e três carros disponíveis (FLN-01 de 50 kg, FLN-02 de 80 kg e FLN-03 de 120 kg). Os pontos e as reservas duram até encerrar a JVM. Todas as etapas usam Hibernate ORM/Panache e JDBC bloqueante, com pool de oito conexões e isolamento READ_COMMITTED.

## Onde encontrar o código

Os pacotes ficam em `src/main/java/br/com/fiap/logistica/` em todas as etapas.

| Pacote | O que avaliar |
|---|---|
| [resource](src/main/java/br/com/fiap/logistica/resource/) | Assinaturas REST, despacho das requisições, simulador HTTP e respostas de erro. |
| [service](src/main/java/br/com/fiap/logistica/service/) | Validação, cadastro, processamento do lote, consulta de disponíveis e planejamento transacional. |
| [model](src/main/java/br/com/fiap/logistica/model/) | Entidades Panache, relacionamentos, estados e restrições do banco. |
| [dto](src/main/java/br/com/fiap/logistica/dto/) | Entradas e respostas JSON de pontos, lotes, rotas e geocodificação. |
| [client](src/main/java/br/com/fiap/logistica/client/) | Cliente HTTP do geocoder, adaptador e tratamento de falhas da consulta externa. |
| [observability](src/main/java/br/com/fiap/logistica/observability/) | Threads, buscas pendentes e tempos registrados por requisição. |

Os [testes](src/test/java/br/com/fiap/logistica/) de contrato HTTP ficam em `resource`. A partir da etapa 02, `service/ConcorrenciaLoteTest` controla a ordem de conclusão das buscas do lote.

## Seguir o histórico

Pare o servidor, leia o diff e faça checkout da próxima etapa. Repita o mesmo pedido após reiniciar. Por exemplo, em ambos os terminais de comando:

```sh
git diff main..01-cadastro-vt -- src/main
git switch 01-cadastro-vt
```

| Branch | Mudança observável |
|---|---|
| `main` | Os quatro recursos síncronos entram em workers. O lote consulta um endereço por vez e o GET materializa todos os disponíveis. |
| `01-cadastro-vt` | Apenas o POST unitário passa a uma virtual thread. O adaptador HTTP síncrono e a transação continuam em sequência. |
| `02-lote-uni` | O lote entra no event loop, sobrepõe até quatro buscas HTTP por requisição e retorna um único resumo. A gravação é adiada até a assinatura e encaminhada ao worker antes de abrir a transação. |
| `03-disponiveis-multi` | O GET entra no event loop e emite um array JSON. Cada leitura JDBC ocorre no worker e entrega DTOs materializados. |
| `04-rotas-vt` e `final` | Planejamento em virtual thread, com a mesma política de reserva. As duas referências apontam para o mesmo commit. |

O log identifica requisição, etapa, índice (−1 para operação sem item), nome da thread, `virtual` e `eventLoop`. O cabeçalho `X-Requisicao` permite acompanhar um pedido específico. Observe separadamente o despacho do recurso, a chamada ao cliente e a entrada no bean transacional.

## Demonstrar as chamadas

O simulador local usa HTTP real e um timer Vert.x. Endereços comuns têm atraso uniforme de 200–800 ms, 20% de ausência e sorteio de um par fixo de coordenadas ilustrativas de Florianópolis. Os quatro endereços abaixo têm precedência. A URL local usa a porta em que a requisição foi recebida, inclusive nos testes com porta aleatória. Para apontar o cliente para outra instância local, configure `aula.geocoder.url` com a URL-base.

| Endereço | Simulador | POST unitário |
|---|---|---|
| `DEMO_OK` | Coordenadas após 300 ms | 201, ponto disponível |
| `DEMO_SEM` | Sem correspondência após 300 ms | 422, SEM_RESULTADO |
| `DEMO_LENTO` | Tenta responder após 2 s | 504, TIMEOUT após 1 s de espera pela leitura |
| `DEMO_FALHA` | 503 após 300 ms | 502, GEOCODER_INDISPONIVEL (também em falha de transporte) |

### Shell

```sh
base=http://127.0.0.1:8080
enviar() {
  curl -sS -i -H "Content-Type: application/json" --data-binary "@exemplos/$2.json" "$base/$1"
}
enviar pontos ponto-ok
enviar pontos ponto-sem-resultado
enviar pontos/lote lote-misto
enviar pontos/lote lote-8
enviar pontos/lote lote-51
curl -sS "$base/pontos/disponiveis"
```

Para demonstrar o desempate, reinicie a aplicação. No mesmo terminal de pedidos:

```sh
enviar pontos rota-a
enviar pontos rota-b
enviar pontos rota-c
curl -sS -X POST "$base/rotas"
curl -sS -X POST "$base/rotas"
curl -sS "$base/pontos/disponiveis"
```

### PowerShell

```powershell
$base = 'http://127.0.0.1:8080'
function Enviar($rota, $arquivo) {
    curl.exe -sS -i -H 'Content-Type: application/json' --data-binary "@exemplos/$arquivo.json" "$base/$rota"
}
Enviar pontos ponto-ok
Enviar pontos ponto-sem-resultado
Enviar pontos/lote lote-misto
Enviar pontos/lote lote-8
Enviar pontos/lote lote-51
curl.exe -sS "$base/pontos/disponiveis"
```

Reinicie a aplicação e envie os três cadastros em sequência:

```powershell
Enviar pontos rota-a
Enviar pontos rota-b
Enviar pontos rota-c
curl.exe -sS -X POST "$base/rotas"
curl.exe -sS -X POST "$base/rotas"
curl.exe -sS "$base/pontos/disponiveis"
```

Com A, B e C nas mesmas coordenadas, o menor ID desempata. FLN-01 leva A e C (40 kg), FLN-02 leva B (25 kg) e FLN-03 continua disponível. O segundo POST devolve `{"rotas":[]}`. O GET devolve `[]`.

## Contratos e transações

O cadastro exige nome e endereço preenchidos, peso positivo com até oito dígitos inteiros e duas casas decimais. A validação de todos os itens do lote (1–100) precede a primeira chamada externa. Cada sucesso abre sua própria transação depois da busca. O lote misto devolve 200 com dois sucessos, uma ausência e um timeout na ordem original. Os erros previstos ficam no item. Uma falha interna pode produzir 500 com rollback da transação afetada e sucessos anteriores já confirmados. Reenviar o lote inteiro pode criar outros pontos. A aplicação faz uma tentativa por gravação.

Na consulta paginada, o teto é o maior ID observado no início da assinatura. Páginas de até 50 pontos avançam por ID. Mudanças de status podem afetar páginas posteriores. A consistência é por página. O cancelamento interrompe o agendamento de novas páginas, e uma leitura em curso pode terminar. Uma falha após os cabeçalhos pode interromper o array.

O planejamento bloqueia a linha do CD para escrita antes de consultar carros e pontos. Cada planejador relê os dados após adquirir o lock. Em ordem de ID dos carros, escolhe a cada parada o ponto mais próximo que cabe, a partir da posição atual, usando Haversine. A rota volta ao CD. Rotas, paradas, carga e estados confirmam juntos.

Na etapa 04, a virtual thread pode esperar pelo lock e pelo JDBC fora do event loop. A heurística percorre um conjunto pequeno na bancada. Um otimizador caro continuaria consumindo CPU durante o cálculo. Para esse caso, limite a concorrência do cálculo de acordo com os núcleos disponíveis e revalide as reservas dentro da transação.

## Medir o lote

Compare `main` com `final`. Em cada checkout, execute o verify, inicie o pacote em uma JVM nova e use um único terminal para a medição. Cada execução envia um aquecimento e cinco repetições sequenciais de oito `DEMO_OK`, valida os oito resultados por rodada e confere os IDs no H2 pela consulta HTTP.

| Branch | Shell | PowerShell com Python 3 no PATH |
|---|---|---|
| `main` | `python3 scripts/medir.py --pico 1` | `python scripts/medir.py --pico 1` |
| `final` | `python3 scripts/medir.py --pico 4` | `python scripts/medir.py --pico 4` |

A duração cobre envio e leitura do corpo. Os cabeçalhos do lote informam o pico de buscas pendentes no adaptador e os tempos acumulados em HTTP e nas chamadas de gravação (incluindo a conclusão da transação). Com sobreposição, esses tempos individuais somados podem exceder a duração do lote. Quatro é um limite por requisição. Consulte as medições reais da entrega com `git notes --ref=aula show final`.

## Desafio

Na branch `final`, abra [o enunciado](DESAFIO.md). A turma implementa `POST /pontos/prevalidar` reutilizando `NovoPonto`, a validação e o cliente assíncrono. Os critérios incluem limite de três buscas, resultados em ordem, falhas por item e preservação do estado do banco.

Os contratos de despacho e a configuração seguem a documentação da plataforma. [Quarkus REST](https://quarkus.io/version/3.33/guides/rest/) · [Virtual threads](https://quarkus.io/version/3.33/guides/virtual-threads/) · [REST Client](https://quarkus.io/version/3.33/guides/rest-client/) · [Panache](https://quarkus.io/version/3.33/guides/hibernate-orm-panache/) · [Paginação com Mutiny](https://smallrye.io/smallrye-mutiny/latest/guides/pagination/)
