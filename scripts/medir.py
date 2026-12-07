"""Mede uma requisição de cada vez. Execute na raiz com a aplicação empacotada ativa."""
import argparse
import json
import time
from pathlib import Path
from urllib.request import Request, urlopen

parser = argparse.ArgumentParser()
parser.add_argument("--base", default="http://127.0.0.1:8080")
parser.add_argument("--pico", type=int, choices=(1, 4), required=True)
args = parser.parse_args()
corpo = Path("exemplos/lote-8.json").read_bytes()


def disponiveis():
    with urlopen(args.base + "/pontos/disponiveis", timeout=20) as resposta:
        return {p["id"] for p in json.load(resposta)}


anteriores = disponiveis()
novos = set()
print("rodada,duracao_ms,pico_http,soma_http_ms,soma_transacoes_ms,criados")
for i in range(6):
    req = Request(args.base + "/pontos/lote", data=corpo, headers={"Content-Type": "application/json"})
    inicio = time.perf_counter()
    with urlopen(req, timeout=30) as resposta:
        bruto = resposta.read()
        duracao = round(1000 * (time.perf_counter() - inicio))
        dados = json.loads(bruto)
        pico, geo, banco = (int(resposta.headers[n]) for n in ("X-Pico-Geocoder", "X-Geo-Ms", "X-Gravacao-Ms"))
    itens = dados["itens"]
    ids = {item["pontoId"] for item in itens if item["resultado"] == "CRIADO"}
    if (dados["total"] != 8 or dados["criados"] != 8 or len(ids) != 8 or pico != args.pico
            or ids & (anteriores | novos) or [item["indice"] for item in itens] != list(range(8))):
        raise RuntimeError(f"Resposta inesperada: pico={pico}, corpo={dados}")
    novos.update(ids)
    print(f"{i or 'aquecimento'},{duracao},{pico},{geo},{banco},{len(ids)}", flush=True)
if disponiveis() != anteriores | novos:
    raise RuntimeError("Os pontos lidos depois das seis rodadas divergem dos IDs criados.")
