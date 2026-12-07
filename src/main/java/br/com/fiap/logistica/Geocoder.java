package br.com.fiap.logistica;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.rest.client.inject.RestClient;

@ApplicationScoped
public class Geocoder {
    @Inject @RestClient ClienteGeo cliente;

    RespostaGeo buscar(Requisicao req, int indice, String endereco) {
        long inicio = req.iniciarBusca(indice);
        try {
            return FalhaGeocoder.exigirCoordenadas(cliente.buscar(req.baseGeo, endereco));
        } catch (RuntimeException erro) {
            if (FalhaGeocoder.normalizar(erro) instanceof FalhaGeocoder falha) throw falha;
            throw erro;
        } finally {
            req.terminarBusca(inicio);
        }
    }
}
