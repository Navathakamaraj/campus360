package com.campus360.repository;

import com.campus360.entity.CollegeEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface CollegeEventRepository extends JpaRepository<CollegeEvent, Long> {
    List<CollegeEvent> findAllByOrderByEventDateDescIdDesc();
}
