package com.campus360.repository;

import com.campus360.entity.CompanyAlias;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface CompanyAliasRepository extends JpaRepository<CompanyAlias, Long> {
    Optional<CompanyAlias> findByAliasIgnoreCase(String alias);
}
