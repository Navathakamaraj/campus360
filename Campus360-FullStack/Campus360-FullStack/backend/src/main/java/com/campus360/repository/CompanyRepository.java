package com.campus360.repository;

import com.campus360.entity.Company;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface CompanyRepository extends JpaRepository<Company, Long> {
    List<Company> findByNormalizedNameOrderByIdAsc(String normalizedName);
    Optional<Company> findFirstByNormalizedNameOrderByIdAsc(String normalizedName);
}
