package com.campus360.repository;

import com.campus360.entity.Person;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface PersonRepository extends JpaRepository<Person, Long> {
    Optional<Person> findByEmailIgnoreCase(String email);
    boolean existsByPhoneAndEmailNotIgnoreCase(String phone, String email);

    @Query("""
        SELECT p FROM Person p
        WHERE LOWER(p.firstName) = LOWER(:firstName)
          AND LOWER(p.lastName) = LOWER(:lastName)
          AND p.dateOfBirth = :dob
          AND LOWER(p.email) <> LOWER(:email)
        """)
    List<Person> findPotentialDuplicates(
        @Param("firstName") String firstName,
        @Param("lastName") String lastName,
        @Param("dob") LocalDate dob,
        @Param("email") String email
    );

    @Query("""
        SELECT p FROM Person p
        WHERE :q IS NULL OR :q = ''
           OR LOWER(CONCAT(p.firstName, ' ', p.lastName)) LIKE LOWER(CONCAT('%', :q, '%'))
           OR LOWER(p.email) LIKE LOWER(CONCAT('%', :q, '%'))
           OR LOWER(COALESCE(p.phone, '')) LIKE LOWER(CONCAT('%', :q, '%'))
        ORDER BY p.id DESC
        """)
    List<Person> search(@Param("q") String q);
}
