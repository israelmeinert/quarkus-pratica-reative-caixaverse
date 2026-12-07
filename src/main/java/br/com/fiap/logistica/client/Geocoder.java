package br.com.fiap.logistica.client;

import br.com.fiap.logistica.dto.RespostaGeo;
import br.com.fiap.logistica.observability.Requisicao;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.rest.client.inject.RestClient;

@ApplicationScoped
public class Geocoder {
    private final ClienteGeo cliente;

    @Inject
    public Geocoder(@RestClient ClienteGeo cliente) {
        this.cliente = cliente;
    }

    public RespostaGeo buscar(Requisicao req, int indice, String endereco) {
        long inicio = req.iniciarBusca(indice);
        try {
            return FalhaGeocoder.exigirCoordenadas(cliente.buscar(req.baseGeo(), endereco));
        } catch (RuntimeException erro) {
            if (FalhaGeocoder.normalizar(erro) instanceof FalhaGeocoder falha) throw falha;
            throw erro;
        } finally {
            req.terminarBusca(inicio);
        }
    }
}
