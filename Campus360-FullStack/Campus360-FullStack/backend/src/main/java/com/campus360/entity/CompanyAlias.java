package com.campus360.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "company_aliases")
public class CompanyAlias extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "alias", nullable = false, unique = true, length = 120)
    private String alias;

    @Column(name = "normalized_name", nullable = false, length = 160)
    private String normalizedName;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "company_id")
    private Company company;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getAlias() { return alias; }
    public void setAlias(String alias) { this.alias = alias; }
    public String getNormalizedName() { return normalizedName; }
    public void setNormalizedName(String normalizedName) { this.normalizedName = normalizedName; }
    public Company getCompany() { return company; }
    public void setCompany(Company company) { this.company = company; }
}
