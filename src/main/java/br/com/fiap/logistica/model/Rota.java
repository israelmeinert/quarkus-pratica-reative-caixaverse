package br.com.fiap.logistica.model;

import io.quarkus.hibernate.orm.panache.PanacheEntityBase;
import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
public class Rota extends PanacheEntityBase {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @ManyToOne(optional = false) public CentroDistribuicao cd;
    @ManyToOne(optional = false) public Veiculo veiculo;
    @Column(nullable = false, precision = 10, scale = 2) public BigDecimal pesoTotalKg;
}
