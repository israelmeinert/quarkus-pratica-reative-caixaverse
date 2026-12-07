# Desafio de bancada · Pré-validar uma remessa

**CaixaVerse FIAP — Quarkus, Mutiny e logística**  
**Duração sugerida de 30 minutos** (25 em dupla e 5 para discussão).  
Comece pela branch `final` do repositório `caixaverse-logistica`.

## O pedido da operação

O operador do CD recebe uma planilha de entregas e quer descobrir quais endereços o geocoder localiza **antes** de cadastrar os pontos. Implemente `POST /pontos/prevalidar`. Uma prévia deve poder ser executada duas vezes sem criar pontos, rotas ou reservas de veículos.

Sua dupla decide como dividir o trabalho. Uma pessoa pode investigar o cliente HTTP assíncrono da aplicação enquanto a outra escreve o primeiro teste de contrato.

```sh
git switch -c desafio/prevalidacao final
./mvnw test
```

No PowerShell, execute `.\mvnw.cmd test`.

## Onde começar na branch `final`

Os nomes abaixo partem do pacote `br.com.fiap.logistica`. Por exemplo, `resource.PontosResource` corresponde a `src/main/java/br/com/fiap/logistica/resource/PontosResource.java`.

| O que procurar | Classes da aplicação | O que observar |
|---|---|---|
| Entrada HTTP | `resource.PontosResource` e `resource.ContextoHttp` | O recurso já atende `/pontos`. Veja como o cadastro e o lote identificam cada requisição. |
| Validação da remessa | `dto.NovoPonto`, `service.Validacao` e `service.EntradaIndexada` | As anotações do DTO definem as regras dos campos. O método `Validacao.lote` verifica a lista inteira e conserva o índice de cada entrada. |
| Busca assíncrona | `client.Geocoder` e `client.ClienteGeo` | O lote chama `Geocoder.buscarAsync` para consultar um endereço. A interface `ClienteGeo` declara a chamada HTTP ao simulador. |
| Resposta e falhas da busca | `dto.RespostaGeo` e `client.FalhaGeocoder` | Confira os campos com as coordenadas e os tipos de falha que o adaptador já reconhece. |
| Comparação com o cadastro | `service.Lotes` e `dto.ResumoLote` | O lote existente cadastra pontos e devolve seus IDs. A prévia tem contrato próprio e devolve coordenadas. |
| Observação da execução | `observability.Requisicao` | Localize o registro de thread e as medidas de buscas pendentes e de pico por requisição. |

A dupla define `ResumoPrevia` e o DTO de cada item no pacote `dto`. O exemplo de resposta na próxima seção especifica os campos esperados.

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

1. **Entrada e resposta.** O recurso recebe `List<NovoPonto>` e devolve `Uni<ResumoPrevia>`. Valide a remessa inteira antes da primeira busca e mantenha o recurso sem transação.
2. **Resultado por endereço.** Cada ocorrência tem seu próprio índice, inclusive quando dois endereços são iguais. Uma falha prevista do geocoder afeta apenas aquele item. Uma exceção interna inesperada deve continuar visível.
3. **Concorrência e ordem.** Use `Multi` para percorrer as entradas. A dupla escolhe a composição que permita sobreposição com até três buscas pendentes por requisição e entregue os resultados na ordem original.
4. **Execução.** Registre a thread na entrada e na recepção do resultado. A prévia usa HTTP assíncrono e deve funcionar sem espera bloqueante, JDBC ou chamada a `service.Cadastro`.

## Teste na bancada

Salve a entrada do exemplo como `previa.json` na raiz do repositório e suba a aplicação com `./mvnw quarkus:dev` ou `.\mvnw.cmd quarkus:dev`. Em outro terminal, execute as três chamadas em sequência. No PowerShell, use `curl.exe`.

```sh
curl -s http://localhost:8080/pontos/disponiveis
curl -i -H "Content-Type: application/json" --data-binary @previa.json http://localhost:8080/pontos/prevalidar
curl -s http://localhost:8080/pontos/disponiveis
```

As duas consultas devem retornar os mesmos IDs se a turma só tiver executado a prévia. Como o GET filtra por status, confira também no H2 a contagem total de `model.Ponto`, as rotas em `model.Rota` e os estados dos veículos em `model.Veiculo`.

Em `src/test/java/br/com/fiap/logistica/`, `resource.ContratoTest` e sua base `resource.Bancada` mostram como testar HTTP real, consultar o H2 e observar os logs. Para o ensaio de respostas fora de ordem, consulte `service.ConcorrenciaLoteTest`. O lote de cadastro usa quatro vagas. Na prévia, o limite é três.

| Caso | Experimento | Como saber que passou |
|---|---|---|
| Contrato misto | Use os quatro endereços do exemplo | 200, total 4, um localizado, índices 0–3 e resultados iguais ao contrato |
| Entrada inválida | Coloque um peso zero na última posição de um lote que começa válido | 400, nenhuma chamada ao geocoder e nenhuma linha nova |
| Falha isolada | Use `DEMO_OK`, `DEMO_FALHA` e `DEMO_OK` | O item central falha e os outros dois recebem coordenadas |
| Ordem e limite | Controle seis buscas com um cliente falso cujo teste consegue concluir cada `Uni` separadamente | Três buscas podem ficar pendentes juntas. A quarta começa após uma conclusão. Complete fora de ordem e verifique os seis índices na resposta |
| Ausência de efeitos | Execute a mesma prévia duas vezes em uma base com ponto já cadastrado | O ponto original e as contagens de pontos, rotas e reservas persistidas se mantêm |

Use as medidas de `observability.Requisicao` para verificar o pico por remessa. Guie o teste de concorrência pela liberação das buscas, sem depender da velocidade da máquina. Mantenha também um teste de integração que atravesse HTTP real até `resource.Simulador`.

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
