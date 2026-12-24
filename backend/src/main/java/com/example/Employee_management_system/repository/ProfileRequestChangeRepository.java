package com.example.Employee_management_system.repository;

import com.example.Employee_management_system.entity.ProfileRequestChange;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface ProfileRequestChangeRepository extends JpaRepository<ProfileRequestChange, Long> {
    List<ProfileRequestChange> findByRequestIdIn(Collection<Long> requestIds);
}
