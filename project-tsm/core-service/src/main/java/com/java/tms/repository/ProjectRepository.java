package com.java.tms.repository;

import com.java.tms.domain.model.Project;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ProjectRepository extends JpaRepository<Project, Integer> {

    /** Lab 11: the import finds the project by the name written in the CSV. */
    Optional<Project> findByName(String name);
}
