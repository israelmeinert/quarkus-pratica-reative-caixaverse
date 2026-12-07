# Desafio de bancada · Pré-validar uma remessa

**CaixaVerse FIAP — Quarkus, Mutiny e logística**  
**Duração sugerida de 30 minutos** (25 em dupla e 5 para discussão).  
Comece pela branch `final` do repositório gerado com o prompt da aula.

## O pedido da operação

O operador do CD recebe uma planilha de entregas e quer descobrir quais endereços o geocoder localiza **antes** de cadastrar os pontos. Implemente `POST /pontos/prevalidar`. Uma prévia deve poder ser executada duas vezes sem criar pontos, rotas ou reservas de veículos.

Sua dupla decide como dividir o trabalho. Uma pessoa pode implementar a chamada HTTP assíncrona e a outra escrever o primeiro teste de contrato.

```sh
git switch -c desafio/prevalidacao final
./mvnw test
```

No PowerShell, execute `.\mvnw.cmd test`. Localize na branch o cliente HTTP assíncrono do lote e os validadores de `NovoPonto`. A rota nova pode reutilizá-los.

## Contrato de entrada e saída

O corpo é um array de 1 a 100 objetos com `nome`, `endereco` e `pesoKg` positivo. Valem as mesmas regras do cadastro, inclusive a precisão do peso. Se o lote for inválido, responda 400 antes de fazer a primeira chamada HTTP.

Use esta remessa para o primeiro teste.

```json
[
  {"nome":"Loja A","endereco":"DEMO_OK","pesoKg":12.50},
  {"nome":"Loja B","endereco":"DEMO_SEM","pesoKg":8.00},
  {"nome":"Loja C","endereco":"DEMO_LENTO","pesoKg":2.00},
  {"nome":"Loja D","endereco":"DEMO_FALHA","pesoKg":4.00}
]
```

O operador recebe **HTTP 200** e um único documento JSON quando todas as buscas terminam.

```json
{
  "total": 4,
  "localizados": 1,
  "itens": [
    {"indice":0,"resultado":"LOCALIZADO","latitude":-27.5979,"longitude":-48.5495},
    {"indice":1,"resultado":"SEM_RESULTADO"},
    {"indice":2,"resultado":"TIMEOUT"},
    {"indice":3,"resultado":"GEOCODER_INDISPONIVEL"}
  ]
}
```

Só inclua latitude e longitude no item localizado. Dois itens com o mesmo endereço conservam seus índices distintos. Uma falha prevista afeta apenas o item correspondente. O prazo de leitura do geocoder é de 1 s.

## Construa a rota

1. **Desenhe a resposta.** Defina o DTO de item e o de resumo. Valide a entrada inteira e atribua índices a partir de zero. Use a assinatura `Uni<ResumoPrevia> prevalidar(List<NovoPonto> pontos)` num recurso REST sem transação.
2. **Faça uma busca por item.** Encadeie o cliente assíncrono que retorna `Uni`. Converta os três resultados esperados de falha no fluxo daquele item. Preserve exceções internas inesperadas.
3. **Limite o trabalho simultâneo.** Percorra as entradas com `Multi`. Permita sobreposição com **até três buscas pendentes por requisição**. Agregue no fim e reconstrua a ordem original pelo índice. O `Uni` de resposta emite um único resumo.
4. **Verifique onde o trabalho ocorre.** O endpoint pode iniciar no event loop e o cliente HTTP espera a rede de forma assíncrona. Mantenha a prévia sem JDBC, espera bloqueante ou chamada ao serviço de cadastro. Registre a thread na entrada e na recepção do resultado para justificar sua escolha.

Se a dupla travar, procure no lote existente o ponto em que `transformToUni` se combina com `merge(limite)`. Identifique também a primeira linha da qual a prévia pode prescindir porque ela gravaria um ponto.

## Teste na bancada

Salve a entrada do exemplo como `previa.json` na raiz do repositório e suba a aplicação com `./mvnw quarkus:dev` ou `.\mvnw.cmd quarkus:dev`. Em outro terminal, execute as três chamadas em sequência. No PowerShell, use `curl.exe`.

```sh
curl -s http://localhost:8080/pontos/disponiveis
curl -i -H "Content-Type: application/json" --data-binary @previa.json http://localhost:8080/pontos/prevalidar
curl -s http://localhost:8080/pontos/disponiveis
```

As duas consultas devem retornar os mesmos IDs se a turma só tiver executado a prévia. No teste automatizado, confira também a contagem total de linhas em `Ponto`, pois a consulta HTTP filtra por status.

| Caso | Experimento | Como saber que passou |
|---|---|---|
| Contrato misto | Use os quatro endereços do exemplo | 200, total 4, um localizado, índices 0–3 e resultados iguais ao contrato |
| Entrada inválida | Coloque um peso zero na última posição de um lote que começa válido | 400, nenhuma chamada ao geocoder e nenhuma linha nova |
| Falha isolada | Use `DEMO_OK`, `DEMO_FALHA` e `DEMO_OK` | O item central falha e os outros dois recebem coordenadas |
| Ordem e limite | Controle seis buscas com um cliente falso cujo teste consegue concluir cada `Uni` separadamente | Três buscas podem ficar pendentes juntas. A quarta começa após uma conclusão. Complete fora de ordem e verifique os seis índices na resposta |
| Ausência de efeitos | Execute a mesma prévia duas vezes em uma base com ponto já cadastrado | O ponto original e as contagens de pontos, rotas e reservas persistidas se mantêm |

Para medir o limite, incremente um contador **na assinatura** do `Uni` de busca e reduza-o em seu término ou cancelamento. Use um contador de pico por requisição. O teste libera uma busca por vez por sinal controlado. Isso permite verificar concorrência sem depender da velocidade da máquina. Mantenha um teste de integração que atravesse HTTP real até o simulador.

## Entrega da dupla

Entregue o commit da rota, os testes com o resultado de `./mvnw verify` e um trecho curto de log anotado. Explique em até quatro linhas por que o cliente recebe um `Uni`, que papel o `Multi` cumpre e onde você poria uma gravação em H2 se o pedido da operação mudasse.

| Critério | Pontos |
|---|---:|
| Contrato JSON, validação prévia e ordem dos resultados | 2 |
| Cliente HTTP assíncrono e justificativa da execução no event loop | 2 |
| Concorrência por requisição limitada a três e demonstrada em teste | 2 |
| Ausência, timeout e indisponibilidade tratados por item | 2 |
| Teste de integração e evidência de que a prévia não produz gravações | 2 |
| **Total** | **10** |

**Discussão final.** Se a operação passar a exigir um resultado parcial a cada endereço resolvido, o que muda no tipo de retorno, na ordem de entrega e na forma como o cliente lê o corpo HTTP?

Em caso de dúvida sobre a API, consulte os exemplos oficiais. [Quarkus REST Client](https://quarkus.io/version/3.33/guides/rest-client/) · [SmallRye Mutiny e concorrência](https://smallrye.io/smallrye-mutiny/latest/tutorials/transforming-items-asynchronously/)
