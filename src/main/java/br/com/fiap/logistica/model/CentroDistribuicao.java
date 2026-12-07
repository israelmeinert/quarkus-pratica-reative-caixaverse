package br.com.fiap.logistica.model;

import io.quarkus.hibernate.orm.panache.PanacheEntityBase;
import jakarta.persistence.*;

@Entity
public class CentroDistribuicao extends PanacheEntityBase {
    @Id public Long id;
    @Column(nullable = false) public String nome;
    @Column(nullable = false) public double latitude;
    @Column(nullable = false) public double longitude;
}
