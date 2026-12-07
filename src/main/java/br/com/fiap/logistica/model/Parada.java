package br.com.fiap.logistica.model;

import io.quarkus.hibernate.orm.panache.PanacheEntityBase;
import jakarta.persistence.*;

@Entity
@Table(uniqueConstraints = @UniqueConstraint(columnNames = {"rota_id", "ordem"}))
public class Parada extends PanacheEntityBase {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @ManyToOne(optional = false) @JoinColumn(name = "rota_id") public Rota rota;
    @OneToOne(optional = false) @JoinColumn(name = "ponto_id", unique = true) public Ponto ponto;
    @Column(nullable = false) public int ordem;
}
